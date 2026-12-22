#!/usr/bin/env python3
"""Readwise OAuth 2.0 login with PKCE.

Opens a browser for Readwise login, handles the callback, and stores tokens.

Usage:
    python auth.py login      # Browser-based OAuth login
    python auth.py status     # Check if logged in
    python auth.py logout     # Clear stored credentials

Tokens are stored in .papertrail.json (next to this script, gitignored)
"""

import base64
import hashlib
import json
import os
import secrets
import sys
import time
import urllib.request
import urllib.error
import urllib.parse
import webbrowser
from http.server import HTTPServer, BaseHTTPRequestHandler
from pathlib import Path

DISCOVERY_URL = "https://readwise.io/o/.well-known/oauth-authorization-server"
CONFIG_PATH = Path(__file__).parent / ".papertrail.json"
REDIRECT_PORT = 6274
REDIRECT_URI = f"http://localhost:{REDIRECT_PORT}/callback"
SCOPES = "openid read write"
CLIENT_NAME = "papertrail"


# ---------------------------------------------------------------------------
# Config storage
# ---------------------------------------------------------------------------

def load_config() -> dict:
    if CONFIG_PATH.exists():
        return json.loads(CONFIG_PATH.read_text())
    return {}


def save_config(config: dict) -> None:
    CONFIG_PATH.write_text(json.dumps(config, indent=2))
    CONFIG_PATH.chmod(0o600)


# ---------------------------------------------------------------------------
# OAuth helpers
# ---------------------------------------------------------------------------

def http_post(url: str, data: dict, headers: dict | None = None) -> dict:
    body = urllib.parse.urlencode(data).encode()
    req = urllib.request.Request(url, data=body, method="POST")
    req.add_header("Content-Type", "application/x-www-form-urlencoded")
    for k, v in (headers or {}).items():
        req.add_header(k, v)
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read())


def http_post_json(url: str, payload: dict) -> dict:
    body = json.dumps(payload).encode()
    req = urllib.request.Request(url, data=body, method="POST")
    req.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read())


def http_get_json(url: str) -> dict:
    with urllib.request.urlopen(url, timeout=30) as resp:
        return json.loads(resp.read())


def discover() -> dict:
    return http_get_json(DISCOVERY_URL)


def register_client(registration_endpoint: str) -> tuple[str, str]:
    result = http_post_json(registration_endpoint, {
        "client_name": CLIENT_NAME,
        "redirect_uris": [REDIRECT_URI],
        "grant_types": ["authorization_code", "refresh_token"],
        "token_endpoint_auth_method": "client_secret_basic",
    })
    return result["client_id"], result["client_secret"]


def generate_pkce() -> tuple[str, str]:
    verifier = secrets.token_urlsafe(48)
    challenge = base64.urlsafe_b64encode(
        hashlib.sha256(verifier.encode()).digest()
    ).rstrip(b"=").decode()
    return verifier, challenge


# ---------------------------------------------------------------------------
# Callback server
# ---------------------------------------------------------------------------

class CallbackHandler(BaseHTTPRequestHandler):
    auth_code: str | None = None
    auth_error: str | None = None
    expected_state: str = ""

    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        if parsed.path != "/callback":
            self.send_response(404)
            self.end_headers()
            return

        params = urllib.parse.parse_qs(parsed.query)
        error = params.get("error", [None])[0]
        code = params.get("code", [None])[0]
        state = params.get("state", [None])[0]

        if error:
            CallbackHandler.auth_error = error
            self._respond("Login failed", f"Error: {error}")
        elif not code or state != CallbackHandler.expected_state:
            self._respond("Invalid callback", "Missing code or state mismatch.")
        else:
            CallbackHandler.auth_code = code
            self._respond("Login successful!", "You can close this tab and return to the terminal.")

    def _respond(self, title: str, message: str):
        self.send_response(200)
        self.send_header("Content-Type", "text/html")
        self.end_headers()
        self.wfile.write(f"<html><body><h1>{title}</h1><p>{message}</p></body></html>".encode())

    def log_message(self, *args):
        pass  # Silence request logging


def wait_for_callback(state: str, timeout: int = 120) -> str:
    CallbackHandler.expected_state = state
    CallbackHandler.auth_code = None
    CallbackHandler.auth_error = None

    server = HTTPServer(("localhost", REDIRECT_PORT), CallbackHandler)
    server.timeout = timeout

    print(f"Waiting for callback on {REDIRECT_URI} (timeout: {timeout}s)...")
    server.handle_request()

    if CallbackHandler.auth_error:
        raise RuntimeError(f"OAuth error: {CallbackHandler.auth_error}")
    if not CallbackHandler.auth_code:
        raise RuntimeError("No authorization code received.")

    return CallbackHandler.auth_code


# ---------------------------------------------------------------------------
# Token exchange
# ---------------------------------------------------------------------------

def exchange_code(token_endpoint: str, code: str, client_id: str,
                  client_secret: str, verifier: str) -> dict:
    credentials = base64.b64encode(f"{client_id}:{client_secret}".encode()).decode()
    return http_post(token_endpoint, {
        "grant_type": "authorization_code",
        "code": code,
        "redirect_uri": REDIRECT_URI,
        "code_verifier": verifier,
    }, headers={"Authorization": f"Basic {credentials}"})


def refresh_tokens(token_endpoint: str, refresh_token: str,
                   client_id: str, client_secret: str) -> dict:
    credentials = base64.b64encode(f"{client_id}:{client_secret}".encode()).decode()
    return http_post(token_endpoint, {
        "grant_type": "refresh_token",
        "refresh_token": refresh_token,
    }, headers={"Authorization": f"Basic {credentials}"})


# ---------------------------------------------------------------------------
# Commands
# ---------------------------------------------------------------------------

def cmd_login() -> None:
    config = load_config()

    print("Discovering OAuth endpoints...")
    metadata = discover()

    # Register client if needed
    if not config.get("client_id"):
        print("Registering client...")
        client_id, client_secret = register_client(metadata["registration_endpoint"])
        config["client_id"] = client_id
        config["client_secret"] = client_secret
        save_config(config)
        print(f"  client_id: {client_id}")
    else:
        print(f"  Using existing client_id: {config['client_id']}")

    verifier, challenge = generate_pkce()
    state = secrets.token_hex(16)

    auth_url = (
        f"{metadata['authorization_endpoint']}"
        f"?response_type=code"
        f"&client_id={urllib.parse.quote(config['client_id'])}"
        f"&redirect_uri={urllib.parse.quote(REDIRECT_URI)}"
        f"&scope={urllib.parse.quote(SCOPES)}"
        f"&code_challenge={challenge}"
        f"&code_challenge_method=S256"
        f"&state={state}"
    )

    print(f"\nOpening browser for Readwise login...")
    print(f"If it doesn't open, visit:\n  {auth_url}\n")
    webbrowser.open(auth_url)

    code = wait_for_callback(state)

    print("Exchanging authorization code for tokens...")
    tokens = exchange_code(
        metadata["token_endpoint"],
        code,
        config["client_id"],
        config["client_secret"],
        verifier,
    )

    config["access_token"] = tokens["access_token"]
    config["refresh_token"] = tokens.get("refresh_token", "")
    config["expires_at"] = time.time() + tokens.get("expires_in", 3600)
    config["auth_type"] = "oauth"
    save_config(config)

    print(f"\nLogin successful! Tokens saved to {CONFIG_PATH}")
    print(f"Access token: {tokens['access_token'][:20]}...")


def cmd_status() -> None:
    config = load_config()
    if not config.get("access_token"):
        print("Not logged in. Run: python auth.py login")
        return

    auth_type = config.get("auth_type", "unknown")
    print(f"Auth type: {auth_type}")
    print(f"Access token: {config['access_token'][:20]}...")

    if auth_type == "oauth":
        expires_at = config.get("expires_at", 0)
        remaining = int(expires_at - time.time())
        if remaining > 0:
            print(f"Expires in: {remaining}s")
        else:
            print("EXPIRED — run: python auth.py refresh")
        print(f"Has refresh token: {bool(config.get('refresh_token'))}")


def cmd_refresh() -> None:
    config = load_config()
    if not config.get("refresh_token"):
        print("No refresh token found. Run: python auth.py login")
        return

    print("Refreshing access token...")
    metadata = discover()
    tokens = refresh_tokens(
        metadata["token_endpoint"],
        config["refresh_token"],
        config["client_id"],
        config["client_secret"],
    )

    config["access_token"] = tokens["access_token"]
    if tokens.get("refresh_token"):
        config["refresh_token"] = tokens["refresh_token"]
    config["expires_at"] = time.time() + tokens.get("expires_in", 3600)
    save_config(config)
    print("Token refreshed!")


def cmd_logout() -> None:
    if CONFIG_PATH.exists():
        CONFIG_PATH.unlink()
        print("Logged out. Credentials removed.")
    else:
        print("Not logged in.")


def get_valid_token() -> tuple[str, str]:
    """Get a valid access token, refreshing if needed. Used by reader.py.

    Returns (token, auth_type) where auth_type is "oauth" or "token".
    """
    config = load_config()
    if not config.get("access_token"):
        raise RuntimeError("Not logged in. Run: python auth.py login")

    auth_type = config.get("auth_type", "token")

    if auth_type == "oauth":
        expires_at = config.get("expires_at", 0)
        if time.time() > expires_at - 60:
            print("Token expired, refreshing...", file=sys.stderr)
            metadata = discover()
            tokens = refresh_tokens(
                metadata["token_endpoint"],
                config["refresh_token"],
                config["client_id"],
                config["client_secret"],
            )
            config["access_token"] = tokens["access_token"]
            if tokens.get("refresh_token"):
                config["refresh_token"] = tokens["refresh_token"]
            config["expires_at"] = time.time() + tokens.get("expires_in", 3600)
            save_config(config)

    return config["access_token"], auth_type


# ---------------------------------------------------------------------------
# Entry point
# ---------------------------------------------------------------------------

if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)

    cmd = sys.argv[1]
    if cmd == "login":
        cmd_login()
    elif cmd == "status":
        cmd_status()
    elif cmd == "refresh":
        cmd_refresh()
    elif cmd == "logout":
        cmd_logout()
    else:
        print(f"Unknown command: {cmd}")
        print(__doc__)
        sys.exit(1)

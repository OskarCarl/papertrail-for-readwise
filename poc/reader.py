#!/usr/bin/env python3
"""Papertrail — CLI for reading Readwise Reader articles on e-ink devices.

Fetches the 5 newest articles from each location (inbox, later, archive, feed),
lets you pick one, and prints its full content.

Usage:
    export READWISE_TOKEN=your_token_here
    python reader.py

    # or
    python reader.py --token your_token_here
"""

import argparse
import html
import os
import re
import sys
import urllib.request
import urllib.error
import json

BASE_URL = "https://readwise.io/api/v3"
LOCATIONS = {
    "new": "Inbox",
    "later": "Later",
    "archive": "Archive",
    "feed": "Feed",
}
MAX_PER_LOCATION = 5


def api_get(endpoint: str, token: str, params: dict | None = None, auth_type: str = "token") -> dict:
    """Make an authenticated GET request to the Readwise Reader API.

    auth_type: "token" for personal access tokens, "oauth" for OAuth tokens.
    Personal tokens use 'Authorization: Token <token>'
    OAuth tokens use 'Authorization: Bearer <token>'
    """
    url = f"{BASE_URL}{endpoint}"
    if params:
        from urllib.parse import urlencode
        url += "?" + urlencode(params)

    req = urllib.request.Request(url)
    prefix = "Bearer" if auth_type == "oauth" else "Token"
    req.add_header("Authorization", f"{prefix} {token}")

    try:
        with urllib.request.urlopen(req) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", errors="replace")
        print(f"HTTP {e.code}: {body}", file=sys.stderr)
        sys.exit(1)
    except urllib.error.URLError as e:
        print(f"Network error: {e.reason}", file=sys.stderr)
        sys.exit(1)


def fetch_url(url: str) -> str:
    """Fetch a URL without authentication (for source_url / raw_source_url)."""
    req = urllib.request.Request(url)
    req.add_header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36")
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            return resp.read().decode("utf-8", errors="replace")
    except Exception as e:
        print(f"Failed to fetch {url}: {e}", file=sys.stderr)
        return ""


def fetch_documents(token: str, location: str, limit: int = MAX_PER_LOCATION, auth_type: str = "token") -> list[dict]:
    """Fetch the newest documents for a given location."""
    data = api_get("/list/", token, {"location": location, "limit": limit}, auth_type)
    return data.get("results", [])


def strip_html(html_content: str) -> str:
    """Convert HTML to plain text suitable for e-ink display."""
    text = re.sub(r"<script[^>]*>.*?</script>", "", html_content, flags=re.DOTALL | re.IGNORECASE)
    text = re.sub(r"<style[^>]*>.*?</style>", "", text, flags=re.DOTALL | re.IGNORECASE)
    text = re.sub(r"</(p|div|h[1-6]|li|blockquote|pre|tr)>", "\n", text, flags=re.IGNORECASE)
    text = re.sub(r"<(br|hr)[^>]*>", "\n", text, flags=re.IGNORECASE)
    text = re.sub(r"<[^>]+>", "", text)
    text = html.unescape(text)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def show_menu(documents_by_location: dict[str, list[dict]]) -> dict | None:
    """Display a numbered menu of all documents and return the user's choice."""
    flat_list = []
    idx = 1

    print("\n" + "=" * 60)
    print("PAPERTRAIL")
    print("=" * 60)

    for location, docs in documents_by_location.items():
        if not docs:
            continue
        label = LOCATIONS.get(location, location)
        print(f"\n--- {label} ---")
        for doc in docs:
            title = doc.get("title", "Untitled")[:70]
            author = doc.get("author", "")
            category = doc.get("category", "")
            author_str = f" by {author}" if author else ""
            print(f"  [{idx}] {title}{author_str}  ({category})")
            flat_list.append(doc)
            idx += 1

    if not flat_list:
        print("\nNo articles found in any location.")
        return None

    print()
    while True:
        try:
            choice = input(f"Select article [1-{len(flat_list)}] (q to quit): ").strip()
            if choice.lower() == "q":
                return None
            n = int(choice)
            if 1 <= n <= len(flat_list):
                return flat_list[n - 1]
            print(f"Please enter a number between 1 and {len(flat_list)}.")
        except ValueError:
            print("Please enter a valid number.")
        except (KeyboardInterrupt, EOFError):
            print()
            return None


def get_content(token: str, doc: dict, debug: bool = False, auth_type: str = "token") -> tuple[str, str]:
    """Try multiple strategies to get the article content.

    Returns (content, source_description).
    """
    doc_id = doc.get("id")

    # Strategy 1: Fetch with html_content and raw_source_url fields
    print("Trying withHtmlContent + withRawSourceUrl...", file=sys.stderr)
    data = api_get("/list/", token, {
        "id": doc_id,
        "withHtmlContent": "true",
        "withRawSourceUrl": "true",
    }, auth_type)
    results = data.get("results", [])
    if not results:
        return "", "no results"

    full = results[0]

    if debug:
        print("\n--- DEBUG: Available fields ---", file=sys.stderr)
        for k, v in full.items():
            val_str = str(v)[:200] if v else "(empty)"
            print(f"  {k}: {val_str}", file=sys.stderr)
        print("--- END DEBUG ---\n", file=sys.stderr)

    # Check html_content field
    html_content = full.get("html_content", "")
    if html_content:
        return html_content, "html_content field"

    # Check raw_source_url (S3 link)
    raw_source_url = full.get("raw_source_url", "")
    if raw_source_url:
        print(f"Fetching from raw_source_url: {raw_source_url[:80]}...", file=sys.stderr)
        content = fetch_url(raw_source_url)
        if content:
            return content, "raw_source_url (S3)"

    # Strategy 2: Fetch from source_url (original article)
    source_url = doc.get("source_url", "") or full.get("source_url", "")
    if source_url:
        print(f"Fetching from source_url: {source_url[:80]}...", file=sys.stderr)
        content = fetch_url(source_url)
        if content:
            return content, "source_url (original)"

    return "", "no content found"


def main():
    parser = argparse.ArgumentParser(description="Papertrail — Readwise Reader CLI for e-ink")
    parser.add_argument(
        "--token",
        help="Readwise access token (or set READWISE_TOKEN env var)",
        default=os.environ.get("READWISE_TOKEN"),
    )
    parser.add_argument(
        "--raw",
        action="store_true",
        help="Print raw HTML instead of plain text",
    )
    parser.add_argument(
        "--debug",
        action="store_true",
        help="Show all fields returned by the API",
    )
    args = parser.parse_args()

    token = args.token
    auth_type = "token"
    if not token:
        # Try to get token from OAuth login (auth.py)
        try:
            from auth import get_valid_token
            token, auth_type = get_valid_token()
            print(f"Using {auth_type} token from poc/.papertrail.json", file=sys.stderr)
        except Exception:
            pass

    if not token:
        print("Error: No access token provided.", file=sys.stderr)
        print("Options:", file=sys.stderr)
        print("  1. Run: python auth.py login       (browser-based OAuth)", file=sys.stderr)
        print("  2. Set READWISE_TOKEN env var", file=sys.stderr)
        print("  3. Use --token <token>", file=sys.stderr)
        print("Get a personal token at https://readwise.io/access_token", file=sys.stderr)
        sys.exit(1)

    print("Fetching articles...", file=sys.stderr)

    documents_by_location = {}
    for location in LOCATIONS:
        docs = fetch_documents(token, location, auth_type=auth_type)
        documents_by_location[location] = docs

    doc = show_menu(documents_by_location)
    if doc is None:
        print("Goodbye.")
        return

    title = doc.get("title", "Untitled")
    author = doc.get("author", "Unknown")

    print(f"\nFetching content for: {title}...", file=sys.stderr)

    content, source = get_content(token, doc, debug=args.debug, auth_type=auth_type)

    if not content:
        print(f"\nError: Could not retrieve content (tried: {source}).", file=sys.stderr)
        print("Run with --debug to see all available fields.", file=sys.stderr)
        sys.exit(1)

    print(f"Content source: {source}", file=sys.stderr)

    print("\n" + "=" * 60)
    print(title)
    if author:
        print(f"by {author}")
    print("=" * 60)
    print()

    if args.raw:
        print(content)
    else:
        print(strip_html(content))


if __name__ == "__main__":
    main()

# Readwise Reader API — Knowledge Base

Reference documentation for building tools on top of the Readwise Reader API.
Discovered through hands-on testing while building an e-ink reader CLI.

**Official docs:** https://readwise.io/reader_api
**Access token:** https://readwise.io/access_token

---

## Authentication

There are **two ways** to authenticate:

### Method 1: Personal Access Token (simple)

All requests require an `Authorization` header:

```
Authorization: Token YOUR_ACCESS_TOKEN
```

Token can be obtained at https://readwise.io/access_token

To verify a token is valid, make a GET request to `https://readwise.io/api/v2/auth/` — expect a `204` response.

### Method 2: OAuth 2.0 with PKCE (browser-based login)

Readwise runs a full OAuth 2.0 authorization server. This enables a "Login with Readwise" flow where users authenticate via the normal web login (email/password or "Sign in with Amazon") and your app receives tokens automatically.

**Discovery endpoints:**
```
GET https://readwise.io/o/.well-known/oauth-authorization-server
GET https://readwise.io/o/.well-known/openid-configuration
```

The OAuth document supplies the authorization, token, and registration endpoints. The
OpenID Connect (OIDC) document supplies the issuer (`https://readwise.io/`) and
UserInfo endpoint (`https://readwise.io/o/userinfo`). They are separate documents;
do not assume their issuer values are identical.

**OAuth endpoints:**

| Endpoint | URL |
|---|---|
| Authorization | `https://readwise.io/o/authorize/` |
| Token | `https://readwise.io/o/token/` |
| Registration | `https://readwise.io/o/register/` |
| Revocation | `https://readwise.io/o/revoke-token/` |
| JWKS | `https://readwise.io/o/.well-known/jwks.json` |

**Supported features:**
- Grant types: `authorization_code`, `implicit`, `refresh_token`
- PKCE: `S256` only
- Scopes: `openid`, `read`, `write`
- Token endpoint auth methods: `none`, `client_secret_basic`, `client_secret_post`
- **Dynamic client registration** — no pre-registration needed

**The OAuth flow:**

```
1. Discover endpoints          → GET /.well-known/oauth-authorization-server
2. Register client (dynamic)   → POST /o/register/  → returns client_id + client_secret
3. Generate PKCE               → verifier (random) + challenge (S256 hash of verifier)
4. Open browser to authorize   → /o/authorize/?response_type=code&client_id=...&redirect_uri=...&scope=openid+read+write&code_challenge=...&code_challenge_method=S256&state=...
5. User logs in                → email/password or "Sign in with Amazon"
6. Callback with auth code     → redirect_uri?code=...&state=...
7. Exchange code for tokens    → POST /o/token/ (grant_type=authorization_code) → access_token + refresh_token
8. Refresh when expired        → POST /o/token/ (grant_type=refresh_token) → new access_token
9. Fetch account identity      → GET /o/userinfo with `Authorization: Bearer <access_token>`
```

**Verified account identity and profile (authenticated probe, 2026-12-29):**

- The token response can include an `id_token`, but an app must not use its claims for
  identity until it validates the JWT signature, issuer, audience, expiry, and nonce.
- `GET https://readwise.io/o/userinfo` with the OAuth access token returned `sub`.
  Use the OIDC issuer plus `sub` as the stable account key; never use email as the key.
  The app stores this as an opaque `issuer|sub` string. Identity and profile URLs are
  accepted only over HTTPS on `readwise.io`; an invalid optional legacy profile URL
  skips that legacy request without blocking verified identity or UserInfo email fallback.
- `GET https://readwise.io/api/v2/user/` with the same Bearer token returned
  `user.email`, `user.id`, and profile metadata. It returned no display/name field.
  Treat this legacy endpoint as best-effort profile metadata, not as the identity
  authority. If it is unavailable, login can still proceed with UserInfo identity.
  Sessions saved before profile support recover a missing profile best-effort at
  restore/Account opening; failure leaves the session intact for manual retry.
- OIDC metadata advertised only `sub` in `claims_supported` and only the `openid`,
  `read`, and `write` scopes. Do not assume profile claims such as `name` or `email`
  are available. The Account page shows email or an explicit unavailable value;
  optional display name is retained only as profile metadata, not as a username.
  Article counts and local database sizes are placeholders marked "Not available yet".

**Client registration request:**
```json
POST https://readwise.io/o/register/
Content-Type: application/json

{
  "client_name": "your-app-name",
  "redirect_uris": ["http://localhost:PORT/callback"],
  "grant_types": ["authorization_code", "refresh_token"],
  "token_endpoint_auth_method": "client_secret_basic"
}
```

**Token exchange request:**
```
POST https://readwise.io/o/token/
Content-Type: application/x-www-form-urlencoded
Authorization: Basic base64(client_id:client_secret)

grant_type=authorization_code&code=<code>&redirect_uri=<uri>&code_verifier=<verifier>
```

**Token refresh request:**
```
POST https://readwise.io/o/token/
Content-Type: application/x-www-form-urlencoded
Authorization: Basic base64(client_id:client_secret)

grant_type=refresh_token&refresh_token=<refresh_token>
```

**Important notes:**
- **OAuth tokens use `Authorization: Bearer <token>`** — NOT `Token <token>`. Personal access tokens use `Token <token>`. The header format depends on the auth type (confirmed from official CLI source: `mcp.ts` line 38).
- Access tokens expire (check `expires_in`), refresh tokens don't
- For desktop/CLI apps: use `http://localhost:PORT/callback` as redirect URI
- For Android: use a custom scheme (e.g. `yourapp://callback`) or App Link
- Reference implementation: https://github.com/readwiseio/readwise-cli/blob/master/src/auth.ts

**Auth header summary:**

| Auth type | Header | Source |
|---|---|---|
| Personal access token | `Authorization: Token <token>` | From readwise.io/access_token |
| OAuth access token | `Authorization: Bearer <token>` | From OAuth flow |

---

## Base URL

```
https://readwise.io/api/v3
```

---

## Endpoints

### Document LIST

```
GET https://readwise.io/api/v3/list/
```

Retrieve documents from your Reader library.

#### Query Parameters

| Parameter | Type | Description |
|---|---|---|
| `id` | string | Get a single document by its unique ID |
| `updatedAfter` | string (ISO 8601) | Fetch only documents updated after this date |
| `location` | string | Filter by location: `new`, `later`, `shortlist`, `archive`, `feed` |
| `category` | string | Filter by category: `article`, `email`, `rss`, `highlight`, `note`, `pdf`, `epub`, `tweet`, `video` |
| `tag` | string | Filter by tag key (up to 5 tags, all must match). Empty value `?tag=` for untagged |
| `limit` | integer | Max results per page (1–100, default 100) |
| `pageCursor` | string | Pagination cursor from a previous response |
| `withHtmlContent` | boolean | Include `html_content` field with full parsed HTML |
| `withRawSourceUrl` | boolean | Include `raw_source_url` field with S3 link to raw source file |

#### Response Format

```json
{
  "count": 2304,
  "nextPageCursor": "01gm6kjzabcd609yepjrmcgz8a",
  "results": [
    {
      "id": "01gwfvp9pyaabcdgmx14f6ha0",
      "url": "https://readwise.io/feed/read/01gwfvp9pyaabcdgmx14f6ha0",
      "source_url": "https://www.example.com/original-article",
      "title": "Article Title",
      "author": "Author Name",
      "source": "Reader RSS",
      "category": "article",
      "location": "new",
      "tags": {},
      "site_name": "Example Site",
      "word_count": 819,
      "reading_time": "4 mins",
      "created_at": "2023-03-26T21:02:51.618751+00:00",
      "updated_at": "2023-03-26T21:02:55.453827+00:00",
      "notes": "",
      "published_date": "2023-03-22",
      "summary": "Brief summary...",
      "image_url": "https://example.com/image.jpg",
      "parent_id": null,
      "reading_progress": 0.15,
      "saved_at": "2023-03-26T21:02:51.618751+00:00",
      "last_moved_at": "2023-03-27T21:03:52.118752+00:00",
      "html_content": "<html>...</html>",
      "raw_source_url": "https://s3.amazonaws.com/..."
    }
  ]
}
```

---

## Document Fields Reference

### Metadata Fields (always present)

| Field | Type | Description |
|---|---|---|
| `id` | string | Unique document identifier |
| `url` | string | Readwise Reader URL (e.g. `https://readwise.io/new/read/<id>`) |
| `source_url` | string | **Original article URL on the web** — can be fetched directly |
| `title` | string | Document title |
| `author` | string | Author name (may be empty) |
| `source` | string | How it was saved (e.g. "Reader RSS", "Reader add from import URL") |
| `category` | string | `article`, `email`, `rss`, `highlight`, `note`, `pdf`, `epub`, `tweet`, `video` |
| `location` | string | `new` (inbox), `later`, `shortlist`, `archive`, `feed` |
| `tags` | object | Tag key-value pairs |
| `site_name` | string | Name of the source site |
| `word_count` | integer | Word count of the document |
| `reading_time` | string | Estimated reading time (e.g. "4 mins") |
| `summary` | string | Auto-generated or provided summary |
| `image_url` | string | Cover/headline image URL |
| `notes` | string | Top-level note on the document |
| `published_date` | string | Original publication date (ISO 8601) |
| `created_at` | string | When added to Reader (ISO 8601, UTC) |
| `updated_at` | string | Last update timestamp (ISO 8601, UTC) |
| `saved_at` | string | When saved (ISO 8601, UTC) |
| `last_moved_at` | string | When last moved between locations |
| `reading_progress` | float | Reading progress (0.0–1.0) |
| `parent_id` | string | Set for highlights/notes, points to parent document |

### Conditional Fields (require query parameters)

| Field | Parameter | Description |
|---|---|---|
| `html_content` | `withHtmlContent=true` | Full parsed HTML content of the article |
| `raw_source_url` | `withRawSourceUrl=true` | Direct Amazon S3 link to raw source file (valid ~1 hour, empty for non-distributable docs) |

---

## How to Get Article Content

There are **three strategies** to retrieve the full text of an article, in order of preference:

### Strategy 1: `html_content` field (recommended)

Pass `withHtmlContent=true` and read the `html_content` field from the response.

```
GET /api/v3/list/?id=<doc_id>&withHtmlContent=true
```

This returns Reader's parsed/cleaned version of the article. Best for consistent formatting.

### Strategy 2: `raw_source_url` (S3 link)

Pass `withRawSourceUrl=true` and fetch the URL in `raw_source_url`.

```
GET /api/v3/list/?id=<doc_id>&withRawSourceUrl=true
```

The S3 link is pre-signed and valid for approximately **1 hour**. No authentication needed to fetch it. Empty for non-distributable documents (e.g. Wisereads previews).

### Strategy 3: `source_url` (original web URL)

The `source_url` field is always present in the metadata. Fetch it directly with a normal HTTP GET (no Readwise auth needed).

```
GET <source_url>
```

This gets the original page as it exists on the web. May require handling paywalls, cookie consent, JavaScript-rendered content, etc. Best used as a fallback.

---

## Locations

| Value | Display Name | Description |
|---|---|---|
| `new` | Inbox | Newly saved, untriaged articles |
| `later` | Later | Saved for later reading |
| `shortlist` | Shortlist | Shortlisted articles |
| `archive` | Archive | Archived articles |
| `feed` | Feed | RSS feed items |

---

## Categories

| Value | Description |
|---|---|
| `article` | Regular web articles |
| `email` | Email newsletters |
| `rss` | RSS feed items |
| `highlight` | Highlights (have `parent_id` set) |
| `note` | Notes attached to highlights |
| `pdf` | PDF documents |
| `epub` | EPUB books |
| `tweet` | Tweets |
| `video` | Videos |

---

## Other Endpoints

### Document CREATE

```
POST https://readwise.io/api/v3/save/
```

Save a new document to Reader. Accepts `url`, `html`, `title`, `author`, `tags`, `location`, `category`, etc.

### Document UPDATE

```
PATCH https://readwise.io/api/v3/update/<document_id>/
```

Update document metadata (location, tags, etc.).

### Document DELETE

```
DELETE https://readwise.io/api/v3/delete/<document_id>/
```

Delete a document and its highlights/notes.

### Bulk Update

```
PATCH https://readwise.io/api/v3/bulk_update/
```

Update multiple documents in one request.

### Tag LIST

```
GET https://readwise.io/api/v3/tags/
```

List all available tags.

---

## Rate Limits

| Endpoint | Limit |
|---|---|
| Document LIST | 20/minute |
| Document CREATE | 50/minute |
| Document DELETE | 20/minute |
| Tag LIST | 20/minute |
| Bulk Update | 20/minute |

### Key facts

- **Per access token, not per app.** Each user authenticates with their own token, so each user gets their own rate limit bucket. Your app's users don't share a rate limit.
- When exceeded, the API returns `429 Too Many Requests`.
- Check the **`Retry-After`** header for the number of seconds to wait before retrying.

### Handling strategy for a mobile app

1. **Respect `Retry-After`** — always read this header on a 429 and wait the specified time before retrying.
2. **Exponential backoff** — if `Retry-After` is absent, use exponential backoff (e.g. 1s, 2s, 4s, 8s...).
3. **Cache aggressively** — store document lists and content locally. Only fetch fresh data on explicit user action (refresh button) or on a reasonable schedule (e.g. every 15 minutes, not every few seconds).
4. **Batch operations** — use `bulk_update` instead of individual `update` calls when moving multiple documents.
5. **Fetch content lazily** — don't pre-fetch `html_content` for all documents. Only fetch full content when the user opens an article. Use metadata-only list calls for browsing.
6. **Queue and retry** — on mobile, network conditions change. Queue failed requests and retry when connectivity returns, respecting rate limits.
7. **Show feedback** — if rate limited, tell the user ("Too many requests, please wait a moment") rather than failing silently.

### Python example: rate-limit-aware request

```python
import time
import urllib.request
import urllib.error

def api_get_with_retry(url: str, token: str, auth_type: str = "token", max_retries: int = 3) -> dict:
    prefix = "Bearer" if auth_type == "oauth" else "Token"
    for attempt in range(max_retries):
        req = urllib.request.Request(url)
        req.add_header("Authorization", f"{prefix} {token}")
        try:
            with urllib.request.urlopen(req) as resp:
                return json.loads(resp.read())
        except urllib.error.HTTPError as e:
            if e.code == 429:
                retry_after = int(e.headers.get("Retry-After", 2 ** attempt))
                print(f"Rate limited. Waiting {retry_after}s...", file=sys.stderr)
                time.sleep(retry_after)
            else:
                raise
    raise RuntimeError("Max retries exceeded")
```

---

## Legal & Terms of Service

Source: [Readwise Terms of Service](https://readwise.io/terms-of-service) (last updated November 2026)

### Is building a third-party client allowed?

**Yes, with caveats.** The TOS explicitly permits API usage and third-party tools:

> "use data mining, robots, scrapers, or similar automated tools to gather information from the Service, **other than through the APIs and MCP servers we provide**"

> "You can also connect **AI assistants and other tools** to your content in any of our apps **through our APIs and MCP servers**"

Using the API is the *approved* method. Scraping is banned; API usage is explicitly allowed.

### Caveats for publishing an app

| Concern | What the TOS says | Practical impact |
|---|---|---|
| **Commercial use** | License is for "personal, non-commercial use" | Restricts the *end user's* license, not the developer's. A **free** app is fine. Charging money is a gray area. |
| **Competing product** | "companies that offer products or services that compete with Readwise may not access or use the Service without written permission" | A simple e-ink reader is unlikely to be a "competitor" (you're not replicating highlights, daily review, AI features). Gray area — consider contacting Readwise. |
| **Branding/trademarks** | "Readwise is not affiliated with, sponsored by, or endorsed by any Third-Party Service" | Don't use Readwise logos. Don't imply endorsement. Pick a distinct app name. |
| **Frame/embed** | "frame or embed any Readwise pages or Readwise Materials without our written consent" | Don't wrap Readwise web pages in a WebView. Build a native reader using the API. |
| **Reselling** | "resell, sublicense, or commercially exploit any part of the Service or its content" | Don't charge for access to Readwise itself. Free app = fine. |

### Recommendations before publishing

1. **Contact Readwise** at hello@readwise.io — describe your use case and ask for explicit permission. They have historically been supportive of third-party tools.
2. **Don't use Readwise branding** — distinct name, no logos, no implied endorsement.
3. **Keep it free** — avoids the "commercial exploitation" gray area entirely.
4. **Build native** — use the API, don't wrap their web app.
5. **Open source** — works in your favor; demonstrates transparency and non-malicious intent.

---

## Gotchas & Lessons Learned

1. **Field name is `html_content`, not `html`** — The `html` field is only used when *creating* documents via the SAVE endpoint. When *reading*, the field is `html_content`.

2. **`withHtmlContent` and `withRawSourceUrl` are separate parameters** — You need to pass each one explicitly. They can be combined in a single request.

3. **`raw_source_url` expires** — The S3 pre-signed URL is valid for ~1 hour. Don't cache it long-term.

4. **Highlights and notes are also "documents"** — They appear in LIST results with `parent_id` set. Filter them out if you only want top-level articles.

5. **`source_url` may point to paywalled content** — Fetching the original URL doesn't guarantee access to the full text.

6. **Location `new` = Inbox** — The API uses `new` but the UI calls it "Inbox".

7. **`html_content` is a body fragment** — Observed: no `<html>`/`<body>` wrapper and no title heading; the app builds its own header from metadata (ADR-0047). Parsers must accept bare fragments. Not yet verified against live responses.

---

## Example: Fetch 5 newest articles per location

```python
import urllib.request
import json

TOKEN = "your_token_here"
BASE = "https://readwise.io/api/v3"

def fetch(location):
    url = f"{BASE}/list/?location={location}&limit=5"
    req = urllib.request.Request(url)
    req.add_header("Authorization", f"Token {TOKEN}")
    with urllib.request.urlopen(req) as resp:
        return json.loads(resp.read())["results"]

for loc in ["new", "later", "archive", "feed"]:
    docs = fetch(loc)
    for d in docs:
        print(f"[{loc}] {d['title']} — {d['author']}")
```

## Example: Get full content of a document

```python
import urllib.request
import json

TOKEN = "your_token_here"
DOC_ID = "01gwfvp9pyaabcdgmx14f6ha0"

url = f"https://readwise.io/api/v3/list/?id={DOC_ID}&withHtmlContent=true&withRawSourceUrl=true"
req = urllib.request.Request(url)
req.add_header("Authorization", f"Token {TOKEN}")

with urllib.request.urlopen(req) as resp:
    doc = json.loads(resp.read())["results"][0]

# Option A: Use Reader's parsed HTML
html = doc.get("html_content", "")

# Option B: Fetch from S3
raw_url = doc.get("raw_source_url", "")
if raw_url:
    with urllib.request.urlopen(raw_url) as resp:
        raw_html = resp.read().decode("utf-8")

# Option C: Fetch original from the web
source_url = doc.get("source_url", "")
if source_url:
    req2 = urllib.request.Request(source_url)
    req2.add_header("User-Agent", "Mozilla/5.0")
    with urllib.request.urlopen(req2) as resp:
        original_html = resp.read().decode("utf-8")
```

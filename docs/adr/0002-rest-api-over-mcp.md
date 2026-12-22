# ADR-0002: REST API v3 over MCP

- **Status:** accepted
- **Date:** 2026-12-22

## Context

Readwise offers two ways to programmatically access Reader data:

1. **REST API v3** (`https://readwise.io/api/v3/`) — traditional HTTP REST endpoints
2. **MCP server** (`https://mcp2.readwise.io/mcp`) — Model Context Protocol server designed for AI agents

The official Readwise CLI uses MCP exclusively. We evaluated both.

## Decision

Use the **REST API v3** directly.

## Consequences

**Positive:**
- **Simpler integration** — standard HTTP calls, no MCP SDK dependency
- **More control** — direct access to all query parameters (`withHtmlContent`, `withRawSourceUrl`, pagination, etc.)
- **Better for mobile** — REST is lighter weight than MCP's JSON-RPC over HTTP+SSE
- **Proven works** — our Python prototype successfully uses REST with both personal and OAuth tokens
- **No SDK lock-in** — can use any HTTP client (Ktor, Retrofit, etc.)

**Negative:**
- **Must handle rate limits manually** — MCP may abstract some of this away
- **No semantic search** — MCP offers vector/search capabilities that REST doesn't
- **Official CLI uses MCP** — we're going against the grain, but REST is documented and supported

**Rate limits (REST):** 20 req/min for LIST, 50 req/min for CREATE, per token. Must be handled gracefully (see ADR-0011).

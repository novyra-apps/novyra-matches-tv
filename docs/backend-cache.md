# Backend cache architecture (PRE-RELEASE REQUIREMENT - design only, nothing deployed)

Status: design document, 2026-11-27. No service deployed, no account created, no spend.
Deploying any of this requires the user's approval for the chosen platform account.

## Why

OpenLigaDB Terms of Use (https://openligadb.de/en/terms-of-use, 07.11.2026):
apps distributed to a larger number of end users should fetch the data once,
centrally, and serve clients from their own cache instead of letting every
device hit the API individually. Direct per-device fetching is acceptable while
the user base is small (current v0.4 behavior: 4 season fetches on cold start,
5-minute in-memory cache, descriptive User-Agent). Before any store release
with real users, the app must move to this central-cache design.

## Design (zero-cost tier, no new paid service)

1. Scheduled fetcher (free serverless cron, e.g. a Cloudflare Worker cron or
   GitHub Actions scheduled workflow - both free, both require an account the
   user must approve):
   - Polls OpenLigaDB `getlastchangedate` per league (cheap call recommended by
     the provider) and only re-fetches `getmatchdata/{league}/{season}` when
     something changed.
   - Live-match windows: at most 1 request per 30-60 s per league; off-live: a
     few requests per day. Jittered, cached, exponential backoff on 429/5xx -
     exactly the provider's fair-use rules.
2. Snapshot store (free tier of the same platform: Workers KV / GitHub Pages
   static JSON). One JSON per league plus a merged `latest.json` with a
   `fetchedAt` timestamp.
3. App change (future v0.5+): RepositoryProvider fetches our snapshot endpoint
   (single request, fast, cacheable by CDN). No per-client direct-API fallback
   at broad scale: if every client could bypass the cache, a snapshot outage
   would fan out into per-client load on OpenLigaDB and defeat the central
   cache. Instead the app serves the last cached snapshot marked stale (with
   its `fetchedAt` time) or shows its existing explicit error/empty state.
   Attribution and ODbL obligations are unchanged: we serve an unmodified copy
   of the data, so it is not a Derivative Database; the app view stays a
   Produced Work with the same attribution line.
4. Failure modes: snapshot stale > N minutes -> app shows the cached snapshot
   with a visible stale marker, or its existing explicit error/empty state;
   never a silent per-client direct fetch, never fabricated or demo data.

## Cost and authority

- Expected cost: $0 within free tiers (requests/day are far below free limits).
- Needs before deploy: user approval to create one platform account (Cloudflare
  or GitHub Actions on a Novyra-owned repo). No approval requested or assumed
  yet; this document is preparation only.
- Data authority: results/fixtures remain provider-supplied only; the cache
  adds no real-time authority of its own and no live-status inference.

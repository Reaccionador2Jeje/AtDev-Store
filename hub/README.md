# AtDev Store Hub

Lightweight metadata API for AtDev Store. Python 3.10+; standard library only.

## Start locally

From the repository root:

```bash
python3 hub/server.py
```

The service listens on `127.0.0.1:8787`. On first start it imports entries from
`catalog/apps.json` into SQLite at `hub-data/store.sqlite3`. The database directory
is created automatically and should be backed up if used persistently.

## Configuration

| Environment variable | Default | Purpose |
|---|---|---|
| `ATDEV_STORE_HOST` | `127.0.0.1` | Bind address |
| `ATDEV_STORE_PORT` | `8787` | Listen port |
| `ATDEV_STORE_DB` | `hub-data/store.sqlite3` | SQLite database path |
| `ATDEV_STORE_CATALOG` | `catalog/apps.json` | Initial catalog |
| `ATDEV_STORE_ADMIN_TOKEN` | unset | Enables authenticated metadata writes |
| `ATDEV_STORE_CORS_ORIGIN` | unset | One allowed browser origin |

Generate an admin token locally, keep it private, and configure it as an environment
secret. Never commit the token or place it in frontend JavaScript. If no token is
configured, write endpoints remain disabled.

## API v1

- `GET /api/v1/health` — service health
- `GET /api/v1/catalog` — complete catalog
- `GET /api/v1/apps/{app_id}` — one app
- `PUT /api/v1/admin/apps/{app_id}` — create or update metadata
- `DELETE /api/v1/admin/apps/{app_id}` — remove metadata

Admin writes require `Authorization: Bearer YOUR_TOKEN` and
`Content-Type: application/json`. The body of a PUT is one app object using the
catalog fields. IDs in the URL and JSON body must match. Metadata validation rejects
unsupported categories/platforms and non-HTTPS links. Request bodies are limited to
256 KiB.

Example:

```bash
curl http://127.0.0.1:8787/api/v1/catalog
curl -X PUT http://127.0.0.1:8787/api/v1/admin/apps/sample-app \
  -H "Authorization: Bearer $ATDEV_STORE_ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{"id":"sample-app","name":"Sample App","description":"A sample listing.","category":"other","platforms":["Linux"],"repository":"https://github.com/example/sample-app"}'
```

## Important deployment notes

This is an initial, dependency-free Hub implementation, not a complete public app-store
infrastructure. It stores and serves listing metadata only: it does not accept package
uploads, run installers, authenticate public developer accounts, moderate submissions,
or cryptographically sign releases. Do not expose the development HTTP server directly
to the public internet. For a public deployment, put it behind a maintained HTTPS reverse
proxy, restrict admin access, use a strong secret manager, and persist/back up the SQLite
volume. The public storefront still reads the static JSON catalog until a client-side
API integration is added.

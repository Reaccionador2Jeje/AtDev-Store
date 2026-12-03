#!/usr/bin/env python3
"""AtDev Store Hub: small metadata API using only Python's standard library.

This service stores application metadata. It does not host or execute packages.
"""
from __future__ import annotations

import hmac
import json
import os
import re
import sqlite3
import threading
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]
CATALOG_PATH = Path(os.environ.get("ATDEV_STORE_CATALOG", ROOT / "catalog" / "apps.json"))
DB_PATH = Path(os.environ.get("ATDEV_STORE_DB", ROOT / "hub-data" / "store.sqlite3"))
HOST = os.environ.get("ATDEV_STORE_HOST", "127.0.0.1")
PORT = int(os.environ.get("ATDEV_STORE_PORT", "8787"))
ADMIN_TOKEN = os.environ.get("ATDEV_STORE_ADMIN_TOKEN", "")
CORS_ORIGIN = os.environ.get("ATDEV_STORE_CORS_ORIGIN", "")
MAX_BODY = 256 * 1024
APP_ID_RE = re.compile(r"^[a-z0-9][a-z0-9-]{1,48}$")


def connect() -> sqlite3.Connection:
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    db = sqlite3.connect(DB_PATH, timeout=10)
    db.row_factory = sqlite3.Row
    db.execute("PRAGMA journal_mode=WAL")
    db.execute("""CREATE TABLE IF NOT EXISTS apps (
        id TEXT PRIMARY KEY,
        document TEXT NOT NULL,
        updated_at TEXT NOT NULL
    )""")
    return db


def seed_catalog() -> None:
    with connect() as db:
        if db.execute("SELECT COUNT(*) FROM apps").fetchone()[0]:
            return
        if not CATALOG_PATH.is_file():
            return
        catalog = json.loads(CATALOG_PATH.read_text(encoding="utf-8"))
        if not isinstance(catalog, dict) or not isinstance(catalog.get("apps"), list):
            raise ValueError("catalog/apps.json must contain an apps array")
        now = datetime.now(timezone.utc).isoformat()
        for app in catalog["apps"]:
            if isinstance(app, dict) and isinstance(app.get("id"), str):
                db.execute(
                    "INSERT OR IGNORE INTO apps(id, document, updated_at) VALUES (?, ?, ?)",
                    (app["id"], json.dumps(app, ensure_ascii=False), now),
                )


def get_catalog() -> dict:
    with connect() as db:
        rows = db.execute("SELECT document FROM apps ORDER BY id").fetchall()
    apps = [json.loads(row["document"]) for row in rows]
    return {
        "schemaVersion": 1,
        "updatedAt": datetime.now(timezone.utc).date().isoformat(),
        "apps": apps,
    }


def validate_app(app: object, expected_id: str | None = None) -> tuple[bool, str]:
    if not isinstance(app, dict):
        return False, "Request body must be a JSON object"
    app_id = app.get("id")
    if not isinstance(app_id, str) or not APP_ID_RE.fullmatch(app_id):
        return False, "id must be lowercase kebab-case (2-49 characters)"
    if expected_id is not None and app_id != expected_id:
        return False, "Path app ID must match body id"
    for field in ("name", "description"):
        if not isinstance(app.get(field), str) or not app[field].strip():
            return False, f"{field} is required"
    if app.get("category") not in {
        "system", "development", "games", "productivity", "multimedia", "other"
    }:
        return False, "category is not supported"
    platforms = app.get("platforms")
    if not isinstance(platforms, list) or not platforms or any(
        p not in {"Android", "Linux", "Windows", "Web"} for p in platforms
    ):
        return False, "platforms must be a non-empty array of supported platforms"
    from urllib.parse import urlparse as parse_url
    for field in ("repository", "releases", "homepage", "icon"):
        value = app.get(field)
        if value in (None, ""):
            continue
        if not isinstance(value, str):
            return False, f"{field} must be an HTTPS URL"
        parsed = parse_url(value)
        if parsed.scheme != "https" or not parsed.netloc:
            return False, f"{field} must be an HTTPS URL"
    if "sha256" in app and (
        not isinstance(app["sha256"], str)
        or not re.fullmatch(r"[a-fA-F0-9]{64}", app["sha256"])
    ):
        return False, "sha256 must contain exactly 64 hexadecimal characters"
    return True, ""


class HubHandler(BaseHTTPRequestHandler):
    server_version = "AtDevStoreHub/0.1"

    def log_message(self, fmt: str, *args: object) -> None:
        print(f"[{self.log_date_time_string()}] {self.address_string()} {fmt % args}")

    def send_json(self, status: int, payload: object) -> None:
        raw = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Cache-Control", "no-store")
        if CORS_ORIGIN:
            self.send_header("Access-Control-Allow-Origin", CORS_ORIGIN)
            self.send_header("Vary", "Origin")
        self.end_headers()
        self.wfile.write(raw)

    def do_OPTIONS(self) -> None:
        self.send_response(204)
        if CORS_ORIGIN:
            self.send_header("Access-Control-Allow-Origin", CORS_ORIGIN)
            self.send_header("Access-Control-Allow-Methods", "GET, PUT, DELETE, OPTIONS")
            self.send_header("Access-Control-Allow-Headers", "Authorization, Content-Type")
            self.send_header("Vary", "Origin")
        self.send_header("Content-Length", "0")
        self.end_headers()

    def do_GET(self) -> None:
        path = urlparse(self.path).path.rstrip("/") or "/"
        if path == "/api/v1/health":
            self.send_json(200, {"ok": True, "service": "atdev-store-hub", "version": "0.1.0"})
            return
        if path == "/api/v1/catalog":
            self.send_json(200, get_catalog())
            return
        match = re.fullmatch(r"/api/v1/apps/([a-z0-9][a-z0-9-]{1,48})", path)
        if match:
            app_id = match.group(1)
            with connect() as db:
                row = db.execute("SELECT document FROM apps WHERE id = ?", (app_id,)).fetchone()
            if row is None:
                self.send_json(404, {"error": "app_not_found"})
            else:
                self.send_json(200, json.loads(row["document"]))
            return
        self.send_json(404, {"error": "not_found"})

    def _authorized(self) -> bool:
        if not ADMIN_TOKEN:
            self.send_json(503, {"error": "admin_api_disabled", "message": "Set ATDEV_STORE_ADMIN_TOKEN"})
            return False
        supplied = self.headers.get("Authorization", "")
        expected = f"Bearer {ADMIN_TOKEN}"
        if not hmac.compare_digest(supplied, expected):
            self.send_json(401, {"error": "unauthorized"})
            return False
        return True

    def _read_json(self) -> object | None:
        if self.headers.get("Content-Type", "").split(";", 1)[0].strip().lower() != "application/json":
            self.send_json(415, {"error": "content_type_must_be_application_json"})
            return None
        try:
            size = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            self.send_json(400, {"error": "invalid_content_length"})
            return None
        if size < 1 or size > MAX_BODY:
            self.send_json(413 if size > MAX_BODY else 400, {"error": "invalid_body_size"})
            return None
        try:
            return json.loads(self.rfile.read(size))
        except (json.JSONDecodeError, UnicodeDecodeError):
            self.send_json(400, {"error": "invalid_json"})
            return None

    def do_PUT(self) -> None:
        path = urlparse(self.path).path.rstrip("/")
        match = re.fullmatch(r"/api/v1/admin/apps/([a-z0-9][a-z0-9-]{1,48})", path)
        if not match:
            self.send_json(404, {"error": "not_found"})
            return
        if not self._authorized():
            return
        app = self._read_json()
        if app is None:
            return
        app_id = match.group(1)
        valid, reason = validate_app(app, app_id)
        if not valid:
            self.send_json(422, {"error": "invalid_app", "message": reason})
            return
        now = datetime.now(timezone.utc).isoformat()
        with connect() as db:
            db.execute(
                """INSERT INTO apps(id, document, updated_at) VALUES (?, ?, ?)
                   ON CONFLICT(id) DO UPDATE SET document=excluded.document, updated_at=excluded.updated_at""",
                (app_id, json.dumps(app, ensure_ascii=False), now),
            )
        self.send_json(200, {"ok": True, "app": app, "updatedAt": now})

    def do_DELETE(self) -> None:
        path = urlparse(self.path).path.rstrip("/")
        match = re.fullmatch(r"/api/v1/admin/apps/([a-z0-9][a-z0-9-]{1,48})", path)
        if not match:
            self.send_json(404, {"error": "not_found"})
            return
        if not self._authorized():
            return
        with connect() as db:
            cursor = db.execute("DELETE FROM apps WHERE id = ?", (match.group(1),))
        if cursor.rowcount == 0:
            self.send_json(404, {"error": "app_not_found"})
        else:
            self.send_json(200, {"ok": True, "deleted": match.group(1)})


def main() -> None:
    seed_catalog()
    server = ThreadingHTTPServer((HOST, PORT), HubHandler)
    print(f"AtDev Store Hub listening on http://{HOST}:{PORT}")
    print("Metadata API only; package downloads and uploads are not implemented.")
    if not ADMIN_TOKEN:
        print("Admin write API disabled: set ATDEV_STORE_ADMIN_TOKEN to enable it.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nStopping AtDev Store Hub...")
    finally:
        server.server_close()


if __name__ == "__main__":
    main()

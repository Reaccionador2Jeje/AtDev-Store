#!/usr/bin/env python3
"""Validate AtDev Store application metadata before publication."""
from __future__ import annotations
import argparse
import hashlib
import json
import re
import sys
from pathlib import Path
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "catalog" / "apps.json"
CATEGORIES = {"system", "development", "games", "productivity", "multimedia", "other"}
PLATFORMS = {"Android", "Linux", "Windows", "Web"}
ID_RE = re.compile(r"^[a-z0-9][a-z0-9-]{1,48}$")

def https_url(value: object, field: str, app_id: str, errors: list[str], optional: bool = True) -> None:
    if value in (None, "") and optional:
        return
    if not isinstance(value, str):
        errors.append(f"{app_id}: {field} must be a URL string")
        return
    parsed = urlparse(value)
    if parsed.scheme != "https" or not parsed.netloc:
        errors.append(f"{app_id}: {field} must use a valid HTTPS URL")

def validate(data: object) -> list[str]:
    errors: list[str] = []
    if not isinstance(data, dict):
        return ["Catalog root must be a JSON object"]
    if data.get("schemaVersion") != 1:
        errors.append("schemaVersion must be 1")
    apps = data.get("apps")
    if not isinstance(apps, list):
        return errors + ["apps must be an array"]
    seen: set[str] = set()
    for index, app in enumerate(apps):
        prefix = f"apps[{index}]"
        if not isinstance(app, dict):
            errors.append(f"{prefix} must be an object")
            continue
        app_id = app.get("id")
        if not isinstance(app_id, str) or not ID_RE.fullmatch(app_id):
            errors.append(f"{prefix}: id must be lowercase kebab-case (2-49 chars)")
            app_id = f"entry-{index}"
        elif app_id in seen:
            errors.append(f"{prefix}: duplicate id '{app_id}'")
        seen.add(app_id)
        for field in ("name", "description"):
            value = app.get(field)
            if not isinstance(value, str) or not value.strip():
                errors.append(f"{app_id}: {field} is required")
        category = app.get("category")
        if category not in CATEGORIES:
            errors.append(f"{app_id}: unsupported category '{category}'")
        platforms = app.get("platforms")
        if not isinstance(platforms, list) or not platforms:
            errors.append(f"{app_id}: platforms must be a non-empty array")
        elif any(p not in PLATFORMS for p in platforms):
            errors.append(f"{app_id}: platforms may only contain {', '.join(sorted(PLATFORMS))}")
        for field in ("repository", "releases", "homepage", "icon"):
            https_url(app.get(field), field, app_id, errors)
        if "sha256" in app and not re.fullmatch(r"[a-fA-F0-9]{64}", str(app["sha256"])):
            errors.append(f"{app_id}: sha256 must contain exactly 64 hexadecimal characters")
    return errors

def main() -> int:
    parser = argparse.ArgumentParser(description="Validate an AtDev Store catalog or app manifest.")
    parser.add_argument("file", nargs="?", type=Path, default=CATALOG, help="JSON catalog file")
    parser.add_argument("--sha256", action="store_true", help="Print the SHA-256 digest of the validated file")
    args = parser.parse_args()
    try:
        raw = args.file.read_bytes()
        data = json.loads(raw)
    except FileNotFoundError:
        print(f"ERROR: file not found: {args.file}", file=sys.stderr)
        return 2
    except (OSError, json.JSONDecodeError) as exc:
        print(f"ERROR: cannot read valid JSON: {exc}", file=sys.stderr)
        return 2
    errors = validate(data)
    if errors:
        for error in errors:
            print(f"ERROR: {error}")
        print(f"Validation failed with {len(errors)} error(s).")
        return 1
    print(f"OK: {len(data['apps'])} application(s) passed AtDev Store validation.")
    if args.sha256:
        print(f"SHA256  {hashlib.sha256(raw).hexdigest()}  {args.file}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())

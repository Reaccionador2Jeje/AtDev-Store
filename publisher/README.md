# AtDev Store Publisher

The Publisher is the first command-line tool for preparing application metadata for the AtDev Store catalog.

## Requirements

- Python 3.10 or newer
- No third-party Python packages

## Validate the current catalog

From the repository root:

```bash
python3 publisher/atdev_store_publish.py
```

Validate another catalog and print its digest:

```bash
python3 publisher/atdev_store_publish.py ./my-catalog.json --sha256
```

## Metadata rules

- Unique lowercase kebab-case application ID
- Name and description
- One supported category
- At least one supported platform
- HTTPS links for repository, releases, homepage and icon
- Optional SHA-256 value must be 64 hexadecimal characters

The CLI validates metadata only. It does not upload files, create GitHub releases, sign packages, or install software. Those capabilities will be added as separate, auditable components.

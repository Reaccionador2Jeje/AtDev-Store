# AtDev Store

Official open-source application and game store for AtDev projects and independent developers.

## Current version

A lightweight responsive web storefront/PWA with a searchable catalog, category filters, application detail views, and links to project releases and source repositories. It uses plain HTML, CSS, and JavaScript with no build step or third-party runtime dependencies.

## Run locally

Run `python3 -m http.server 8080` from the repository root and open `http://localhost:8080`.

## Catalog

Add entries to `catalog/apps.json` using schema version 1. Each app has a unique `id`, `name`, `description`, `category`, `platforms`, and verified HTTPS repository/release links.

## Roadmap

1. Web catalog and installable PWA
2. Publisher metadata and validation CLI
3. Signed catalog, publisher identity, and SHA-256 package verification
4. Native Linux and Android clients
5. Windows client and repository support

AtDev Store currently directs users to project release pages; it does not execute installers or claim to verify package signatures yet.

## Security

Treat downloaded packages as untrusted until their publisher and checksums are verified. The catalog is metadata only.

## License

MIT

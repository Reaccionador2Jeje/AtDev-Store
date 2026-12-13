# AtDev — Corporate Portal & Store

The public website for AtDev, an independent technology group originating in Chile. The project combines the corporate website and the AtDev Store catalog while preserving the existing publishing tools and API.

## Public website

- Corporate homepage: https://reaccionador2jeje.github.io/AtDev-Store/
- Software catalog: https://reaccionador2jeje.github.io/AtDev-Store/store.html
- Git administration: https://reaccionador2jeje.github.io/AtDev-Store/admin.html

## Corporate portal

The root page introduces AtDev, its divisions, selected projects, working principles and links to the public catalog. It is a static, responsive site designed for GitHub Pages. No backend or build step is required.

## Store

The original AtDev Store remains available at `store.html`. Existing catalog, search, filters, product details, release downloads, publisher CLI, Git Admin and Hub API integrations are retained.

## AtDev Contributors\n\nThe volunteer contributor program is documented in `CONTRIBUTORS.md`. Its public information page is `team.html`. AtDev Contributors is designed as a 100% remote, asynchronous team across Chile and Latin America, with no physical-office or in-person-meeting requirement. Recruitment is currently in preparation and is not open until adult moderation, privacy-conscious contact and project contribution rules are ready.\n\n## Run locally

From the repository root:

```bash
python3 -m http.server 8080
```

Open http://localhost:8080.

## Catalog validation

Requires Python 3.10 or newer; no third-party dependencies:

```bash
python3 publisher/atdev_store_publish.py --sha256
```

Catalog data lives in `catalog/apps.json`; schema is in `schemas/`. See [Publisher documentation](publisher/README.md), [Hub API documentation](hub/README.md), [Android app documentation](android/README.md), and [contribution guide](CONTRIBUTING.md).

## Deployment

GitHub Actions deploys the repository to GitHub Pages when changes are pushed to `main`. The site is static and does not require a paid hosting service.

## Security and product status

AtDev describes projects according to their actual development state. The Store catalog lists software metadata and links to releases; users should verify file origins and integrity before installing downloads. The Hub API stores listing metadata and does not execute installers.

## Organization

AtDev currently operates as an independent technology group. Division names describe areas of work and do not imply separate incorporated legal entities.

## License

MIT (see [LICENSE](LICENSE)).

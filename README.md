# AtDev Store

Official open-source application and game store for AtDev projects and independent developers.

## Website

The public storefront is deployed automatically with GitHub Pages: https://reaccionador2jeje.github.io/AtDev-Store/ . Every push to `main` that changes the website or catalog triggers a deployment. The site is static and free to host; the Hub API remains a separate service.

## Current implementation

- Responsive web storefront with search, category filters, and application details
- Native Android app with AtDev Accounts OIDC sign-in (PKCE)
- Automated Android debug APK builds through GitHub Actions
- JSON catalog at `catalog/apps.json`
- Installable PWA with an offline application shell
- Publisher CLI for catalog metadata validation
- JSON Schema for catalog structure
- GitHub Actions validation on catalog changes and pull requests
- SQLite-backed AtDev Store Hub API with authenticated metadata administration
- Git Admin web panel for catalog CRUD and direct GitHub commits (fine-grained token held in memory only)
- Curated ecosystem catalog covering 4 Android applications and 10 operating-system projects
- Product type and development status metadata for each ecosystem listing
- Optional storefront integration with the Hub API and automatic static-catalog fallback
- Automated Hub API tests
- Contribution guide for community listings

## Run locally

```bash
python3 -m http.server 8080
```

Open http://localhost:8080.

## Validate a catalog

Requires Python 3.10 or newer; no third-party dependencies:

```bash
python3 publisher/atdev_store_publish.py --sha256
```

Open `admin.html` on the deployed site to manage catalog entries. Create a GitHub fine-grained token restricted to this repository with `Contents: Read and write`; the panel never stores the token. See [Publisher documentation](publisher/README.md), [Hub API documentation](hub/README.md), [Android app documentation](android/README.md), and [contribution guide](CONTRIBUTING.md).

## Catalog format

Edit `catalog/apps.json` using schema version 1. Each entry requires a unique lowercase kebab-case `id`, `name`, `description`, a supported `category`, and at least one supported `platform`. Project links must use HTTPS. The curated AtDev ecosystem catalog currently includes native Android application projects and operating-system projects; command-line tools that merely run in Termux and web-only services are not classified as Android apps. Development status is shown honestly in each entry.

## Architecture roadmap

1. Web catalog and PWA client
2. Publisher metadata and automated validation
3. AtDev Store Hub API and catalog moderation (initial metadata API implemented)
4. Signed catalog, publisher identity, and package integrity verification
5. Native Linux client and Android app (initial Android client implemented)
6. Windows client and repository integration

## Security

The current catalog is metadata and links to project release pages. The Hub stores listing metadata only; it does not execute installers, host package files, verify publisher identity, or claim package signatures are valid yet. Treat downloaded files as untrusted until their origin and integrity are independently verified.

## License

MIT


## Descargas desde la tienda

Las fichas de producto consultan las últimas publicaciones públicas de cada repositorio
AtDev mediante la API de GitHub y presentan los archivos binarios adjuntos (por ejemplo,
APK, ISO, IMG o paquetes) como descargas dentro de AtDev Store. El usuario inicia la
descarga desde la ficha del producto; no necesita abrir GitHub Releases ni GitHub Actions.
Los archivos se sirven desde el alojamiento público de los artefactos del repositorio,
por lo que esta versión no duplica ni almacena los binarios en el servidor de AtDev Store.

Se consultan los assets de las últimas diez versiones y archivos del repositorio con
extensiones de distribución reconocidas (APK, AAB, ISO, IMG, NPK, paquetes y formatos
retro compatibles). Los archivos Git individuales de más de 100 MiB no se ofrecen desde
el árbol del repositorio. Los proyectos sin binarios mostrarán un mensaje informativo. GitHub Actions no se
usa como destino de descarga: los artefactos efímeros de Actions no se consideran
publicaciones de software. Para distribuir instaladores estables, cada proyecto debe
adjuntar sus archivos a una publicación pública de versión.

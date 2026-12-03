# Contributing to AtDev Store

Thanks for helping improve the open application and game catalog.

## Add an application

1. Fork the repository and create a branch.
2. Add an entry to `catalog/apps.json`.
3. Use a unique lowercase kebab-case ID.
4. Provide accurate descriptions, supported platforms, and official HTTPS project links.
5. Do not invent release URLs or list assets that have not been published.
6. Run `python3 publisher/atdev_store_publish.py`.
7. Open a pull request with the project name and its official source.

## Package safety

AtDev Store catalog entries are metadata. A catalog listing is not a security endorsement. Never submit executables, scripts, or archives as source code in a metadata pull request. Package signing and publisher verification will be handled by a separate release workflow.

## Categories

`system`, `development`, `games`, `productivity`, `multimedia`, `other`.

## Platforms

`Android`, `Linux`, `Windows`, `Web`.

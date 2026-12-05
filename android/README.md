# AtDev Store for Android

Native Android client for AtDev Store. Package: `dev.atdev.store`.

## Features

- Native Android interface and application catalog.
- Lists binary files attached to public project releases and supported binary files committed to project repositories directly inside each product card.
- Downloads APK, ISO, IMG and other published assets through Android DownloadManager into the device Downloads folder; it does not open the GitHub Releases page.
- Opens project release pages and source repositories.
- Sign-in through AtDev Accounts using OpenID Connect Authorization Code + PKCE.
- Browser-based authentication; the app never collects or stores account passwords.
- Access and refresh tokens stay in process memory and are cleared on sign-out or process exit.
- Refresh token revocation through the AtDev Accounts revocation endpoint on sign-out.

## Build

Requirements: JDK 17, Android SDK 35, Gradle 8.9.

From this directory:

```bash
gradle --no-daemon :app:assembleDebug
```

APK output:

`app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions builds this APK on changes to `android/` and uploads it as the
`atdev-store-android-debug` workflow artifact. Tag `atdev-store-android-vX.Y.Z`
to publish the same installable debug APK as a GitHub Release asset.

The debug APK is for testing. It is not a production release signature; configure
a private Android release keystore in GitHub Actions before distributing stable
production updates. Never commit a keystore or signing password.

## AtDev Accounts OIDC client

The app uses:

- Issuer: `https://atdev-accounts.onrender.com`
- Client ID: `atdev-store-android` (public client; no client secret)
- Redirect URI: `dev.atdev.store://oauth/callback`
- Scopes: `openid profile email offline_access`
- Flow: Authorization Code + PKCE

The matching public client is added to `SEED_CLIENTS` in the AtDev Accounts
Render Blueprint (`Reaccionador2Jeje/atdev-accounts/render.yaml`). Sync the
Blueprint and deploy AtDev Accounts before testing login. The Accounts service
must retain its SQLite database and OIDC signing key across restarts for
reliable account and session continuity.

## Catalog source

The first Android build reads the public JSON catalog from the AtDev Store
GitHub repository. It does not download or install application packages inside
the app yet; each listing opens its project release page.

## Privacy

Passwords are entered only on the AtDev Accounts HTTPS website. The app keeps
OIDC tokens in memory only; closing or restarting the app requires signing in
again. Signing out also requests revocation of the refresh token when one was
issued.

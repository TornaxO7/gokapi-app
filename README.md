# Gokapi App

A [Gokapi] app for a more convenient usage on mobile devices.

![Login screen](./assets/login.png)
![File list](./assets/file-list.png)
![File details](./assets/details.png)

## Building

Requires [Nix](https://nixos.org) with flakes enabled. The dev shell provides JDK 17, Android SDK 35 and
Gradle.

```sh
nix develop            # or: direnv allow
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Without Nix, Android Studio works as well (JDK 17, SDK 35, Build-Tools 35.0.0).

## Tests

```sh
./gradlew testDebugUnitTest
```

The end-to-end tests (`GokapiServerE2ETest`) run against a real Gokapi server. Without the following
variables they are skipped:

```sh
GOKAPI_E2E_URL=http://127.0.0.1:53842 \
GOKAPI_E2E_FULL_KEY=<key with View, Upload, Edit, Delete, Download> \
GOKAPI_E2E_VIEW_KEY=<key with View only> \
./gradlew testDebugUnitTest --tests '*E2ETest*'
```

The test uploads a file of about 12 MB, edits it, downloads it and deletes it afterwards.

## Project structure

```
app/src/main/java/dev/tornax/gokapi/
  data/api/        GokapiApi (Ktor), DTOs, ApiException, ErrorMapping (error messages)
  data/upload/     ChunkUploader (/chunk/add + /chunk/complete)
  data/settings/   CredentialStore (DataStore + Keystore)
  data/            FilesRepository, FileTransfers (download)
  ui/              Screens: login, files, detail, edit, upload; theme, components, Nav
```

## License

GPL-3.0, see [LICENSE](LICENSE). The Inter font is licensed under the SIL Open Font License, see
[docs/Inter-OFL.txt](docs/Inter-OFL.txt).

[Gokapi]: https://github.com/Forceu/gokapi

# Gokapi App

Android-App (Kotlin + Jetpack Compose) zum Verwalten einer [Gokapi](https://github.com/Forceu/gokapi)-Instanz
(v2.x) über deren REST-API.

## Funktionen

- **Login** mit Server-URL und API-Key. Der Key wird mit dem Android Keystore verschlüsselt gespeichert.
- **Dateiliste** mit Suche, Pull-to-Refresh und Logout
- **Details**: Copy URL / Hot URL, QR-Code, per Email teilen (als Anhang), Download nach „Downloads“,
  Edit, Delete
- **Edit**: Download-Limit, Ablaufdatum (Datum + Uhrzeit) und Passwort (setzen, behalten, entfernen)
- **Upload** in Teilen (Chunks) mit Fortschrittsanzeige, Download-Limit, Ablauf in Tagen und Passwort
- **„Teilen → Gokapi“** aus jeder anderen App
- Hell/Dunkel nach Systemeinstellung, Design nach [`docs/design.html`](docs/design.html)
- Sprache nach Systemeinstellung: Deutsch und Englisch (Fallback). Ab Android 13 auch pro App unter
  Einstellungen → Apps → Gokapi → Sprache wählbar. Texte liegen in `app/src/main/res/values*/strings.xml`.

Alle Aktionen werden immer angezeigt. Gokapi bietet keinen Endpoint, um die Rechte eines API-Keys abzufragen.
Lehnt der Server eine Aktion mit `401` ab, erklärt die App, welches Recht dem Key fehlt (z. B. „Delete“).
Gehört die Datei einem anderen Nutzer, sagt sie das stattdessen.

> Hinweis: Neue API-Keys aus der Gokapi-Oberfläche haben standardmäßig **kein** „Download“-Recht.
> Für „Download“ und „Email“ muss es dem Key unter „API“ zusätzlich gegeben werden.

## Bauen

Voraussetzung ist [Nix](https://nixos.org) mit aktivierten Flakes. Die Dev-Shell stellt JDK 17, Android SDK 35 und
Gradle bereit.

```sh
nix develop            # oder: direnv allow
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Ohne Nix geht es auch mit Android Studio (JDK 17, SDK 35, Build-Tools 35.0.0).

## Tests

```sh
./gradlew testDebugUnitTest
```

Die End-to-End-Tests (`GokapiServerE2ETest`) laufen gegen einen echten Gokapi-Server. Ohne die folgenden
Variablen werden sie übersprungen:

```sh
GOKAPI_E2E_URL=http://127.0.0.1:53842 \
GOKAPI_E2E_FULL_KEY=<Key mit View, Upload, Edit, Delete, Download> \
GOKAPI_E2E_VIEW_KEY=<Key nur mit View> \
./gradlew testDebugUnitTest --tests '*E2ETest*'
```

Der Test lädt eine Datei von ca. 12 MB hoch, bearbeitet und lädt sie herunter und löscht sie danach wieder.

## Projektstruktur

```
app/src/main/java/dev/tornax/gokapi/
  data/api/        GokapiApi (Ktor), DTOs, ApiException, ErrorMapping (Fehlertexte)
  data/upload/     ChunkUploader (/chunk/add + /chunk/complete)
  data/settings/   CredentialStore (DataStore + Keystore)
  data/            FilesRepository, FileTransfers (Download / Teilen)
  ui/              Screens: login, files, detail, edit, upload; theme, components, Nav
```

## Lizenz

GPL-3.0, siehe [LICENSE](LICENSE). Die Schrift Inter steht unter der SIL Open Font License, siehe
[docs/Inter-OFL.txt](docs/Inter-OFL.txt).

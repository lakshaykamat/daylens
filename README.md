# Daylens

Daylens is a local, privacy-first Android screen-time tracker built with Kotlin, Jetpack Compose and Material 3. It supports Android 10 and newer.

## Repository layout

- `android/` contains the Android project, Gradle wrapper and app source.
- `landing-page/index.html` is the static landing page. Open it directly in a browser with the adjacent `assets/` folder.
- `server/` contains the NestJS API and MongoDB integration.

### Landing page SEO

The page uses `https://lakshaykamat.github.io/daylens/` as its canonical URL. If the deployment domain changes, update the canonical URL, social metadata, structured data, sitemap and robots file in `landing-page/` together. GitHub Pages project sites serve files under the repository path, so search engines may require the sitemap URL to be submitted directly in Search Console.

The social preview is stored in `landing-page/assets/daylens-social.jpg`. To rebuild it, install Pillow and run `python landing-page/scripts/build-social-image.py`.

## Build and test

Open `android/` in Android Studio with the Android SDK installed. From the repository root, run the Gradle wrapper inside that folder.

```powershell
Set-Location android
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The debug APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`. A JDK compatible with the Gradle wrapper and Android Gradle Plugin is required. Android Studio's bundled JDK can be used through `JAVA_HOME`.

### Signed public releases

The release signing keystore and its password are stored locally in `android/keystore/` and are excluded from Git. Back up both `daylens-release.jks` and `signing.properties` securely. Android updates must use the same signing key. Keep the files private and never upload them to GitHub.

With the signing files present, build the public APK from `android/` using the following command.

```powershell
.\gradlew.bat :app:assembleRelease -PdaylensPublicRelease=true
```

This produces `app/build/outputs/apk/release/app-release.apk` without cloud credentials. Publish it on the GitHub release as `daylens-android.apk` to keep the landing page download links working. Increment `versionCode` and update `versionName` in `android/app/build.gradle.kts` for subsequent releases.

To build the cloud-enabled APK, configure `daylens.apiUrl` and `daylens.apiToken` in the ignored `android/local.properties` file, then run `.\gradlew.bat :app:assembleRelease` from `android/` without the public-release flag. The token is embedded in the APK and can be extracted. The shared token grants access to the API across devices. Use scoped authentication before distributing to untrusted users.

## Using Daylens

1. Open Daylens and enable Usage Access in Android settings.
2. Return to Home to see screen time, unlocks and app usage. Analytics supports day, week and month navigation and selectable chart bars.
3. Open an app to inspect its sessions or change its category.
4. Open **Leaderboard** to rank synced devices by screen time for Today or Week. The lowest screen time takes first place. Each row shows the device name, rank and screen time.

Usage Access is a special Android permission. Daylens continues to show saved history when access is revoked and resumes collection when access is restored.

## Tracking and privacy

Screen time measures the device's interactive screen intervals, which can include the lock screen and launcher. App time measures reconstructed foreground activity separately. Unlocks are counted from keyguard dismissal events. Foreground tracking uses the most recently resumed app, so simultaneous multi-window use is attributed to one app at a time. Adjacent activities in the same app can be merged across a handoff of up to one second.

Events are reconstructed with a lookback, split at local midnight and stored in Room. A session spanning midnight contributes time to both days and counts as a start only on its first day. The initial import and recovery after a gap use up to seven days of system events, subject to Android's event retention. Missing events can make historical totals incomplete. Screen time and summed app time can differ.

WorkManager periodically refreshes usage. Android may delay work due to power management, force stops or permission changes.

Room stores usage and app rules. DataStore holds preferences and a cutoff retained for installations that previously cleared history. Backup is disabled. Cloud upload is off by default.

## Optional cloud sync

Cloud upload is off by default. Enable **Settings → Cloud sync** and review the consent dialog. Set the uploaded device name under **Settings → Device name**. The Android app posts JSON to the configured HTTPS API, which writes it to MongoDB.

### What is uploaded

| Collection | Fields |
| --- | --- |
| `devices` | Random installation ID, device name (or model fallback), manufacturer, brand, model, Android version and SDK, time zone, Daylens version |
| `usage_days` | Installation ID, date, app package names and session start/end times and start flags, screen interval start/end times, exact unlock timestamps |
| `app_settings` | Installation ID, theme, history cutoff, last local sync time, app package names and custom categories |

The server adds a MongoDB ID and update timestamp. Timestamps are Unix milliseconds. The device name can contain a personal name. App package names and precise activity times can reveal sensitive habits.

### What is excluded

Daylens does not upload screen contents or screenshots, message contents, passwords, contacts, location, browsing history, URLs, phone numbers, IMEI, hardware serial numbers, Android advertising IDs, app icons or a full installed-app inventory. Browser app usage can still appear as a package name and time interval. Raw Android usage events and activity class names are not uploaded. The API bearer token is sent in the authorization header for authentication and is not stored in these documents. Network infrastructure may separately log connection metadata.

### Upload behavior

The app posts device metadata, settings and changed usage days to `POST /v1/devices/:deviceId/sync`. The server replaces each submitted document. A deleted day removes the corresponding MongoDB document. The app remembers successfully uploaded day hashes and sends only changed days on later uploads. Large initial uploads are split into batches.

Uploads are one-way. Cloud edits and deletions do not change local history, and reinstalling creates a new installation ID. Unchanged remote days are not checked or restored.

The authenticated `GET /v1/leaderboard?period=today&deviceId=...` and `?period=week&deviceId=...` endpoints return device names, ranks and screen-time totals. The requesting device must have cloud sync enabled and have completed an upload. Rankings use each device's local date, with weeks starting Monday. Results reflect the latest uploads.

Turning cloud sync off hides the device from the leaderboard through `POST /v1/devices/:deviceId/leaderboard/hide`. If the device is offline, Android queues the request until a connection is available. Other devices may still see the old ranking until the request succeeds. Previously uploaded data remains in the cloud. Enabling sync and completing an upload makes the device visible again. Devices running older app versions without the visibility flag are excluded from rankings.

Android schedules background work about every 15 minutes and requests sync when the app opens or settings change. Android can delay work. Offline changes remain pending for retry. Turning sync off stops future syncs, although an in-flight request may finish. Existing cloud records remain until deleted.

Reinstalling the app creates a new installation ID. This setup does not provide account-based cross-device sync or recovery after app data is removed.

### Set up the API

The NestJS service in `server/` requires Node.js 22.16 or newer and a MongoDB instance such as Atlas. Run the setup commands from the repository root.

1. Copy `server/.env.example` to `server/.env`. Set `MONGODB_URI`, `MONGODB_DB` and a random `API_TOKEN` of at least 32 characters. Use a least-privilege MongoDB account. Keep the file private.
2. Generate a token with `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"`.
3. Run the following commands.

```powershell
Set-Location server
npm ci
npm run build
npm start
```

The API listens on `127.0.0.1:3000` by default. Deploy it behind an HTTPS reverse proxy or on a managed host with TLS. Set `HOST=0.0.0.0` and `PORT` as required by the host. Configure MongoDB network access for the API host. No database credentials belong in the Android app.

### Android build configuration

Set `DAYLENS_API_URL` and `DAYLENS_API_TOKEN` in the Gradle process environment. Alternatively, put `daylens.apiUrl` and `daylens.apiToken` in the ignored `android/local.properties` file. Environment variables take precedence. Use `https://daylens-alpha.vercel.app` for the URL and the same token configured on the backend.

The app reads these values from `BuildConfig`. Enable Cloud sync in Settings to consent to uploads. Android generates an installation ID and the API creates its MongoDB documents on first sync.

**Build-time values are extractable from the APK.** This shared-token setup is for a trusted personal deployment. Anyone with the token can upload for any device ID. Use user authentication and scoped credentials for a public app. The Android token must match the token configured on the deployed API.

Deploy the updated API before updating the Android app. The API uses the single upload endpoint above. To remove all cloud data for an installation, disable uploads first and delete its documents from `usage_days`, `app_settings` and `devices` administratively.

### Server tests

```powershell
Set-Location server
npm test
$env:MONGODB_TEST_URI = "mongodb://127.0.0.1:27017"
npm run test:integration
Remove-Item Env:MONGODB_TEST_URI
```

The integration test creates and drops a uniquely named test database. Use a test MongoDB instance with permission to create and drop databases.

## Project structure

- `android/app/src/main/java/com/example/daylens/tracking` contains event reconstruction, Android usage access, app metadata and periodic reminders.
- `data` contains Room, preferences and the repository.
- `domain/statistics` contains usage summaries, period calculations and category totals.
- `presentation` contains the view model and app-picker data preparation.
- `ui/screens` contains the individual Compose screens.
- `ui/components` contains reusable icons, charts, headers and rows.
- `ui/theme`, `ui/format` and `ui/util` contain design tokens, display formatting and Android settings helpers.
- `ui/DaylensApp.kt` connects screens to the view model and owns navigation.
- `android/app/src/test` covers session reconstruction, calendar boundaries, daylight-saving transitions and totals.

The other Android packages listed above are under `android/app/src/main/java/com/example/daylens/`.

<div align="center">
  <img src="landing-page/assets/daylens-logo.webp" width="88" alt="Daylens logo">
  <h1>Daylens</h1>
  <p><strong>Privacy-first screen time and app usage insights for Android.</strong></p>
  <p>
    <a href="https://lakshaykamat.github.io/daylens/">Website</a> ·
    <a href="https://github.com/lakshaykamat/daylens/releases/latest">Latest release</a> ·
    <a href="https://lakshaykamat.github.io/daylens/privacy.html">Privacy policy</a> ·
    <a href="https://github.com/lakshaykamat/daylens/issues">Issues</a>
  </p>
  <p>
    <a href="https://github.com/lakshaykamat/daylens/actions/workflows/landing-page.yml"><img src="https://github.com/lakshaykamat/daylens/actions/workflows/landing-page.yml/badge.svg" alt="Landing page deployment"></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-green.svg" alt="MIT license"></a>
    <img src="https://img.shields.io/badge/Android-10%2B-3DDC84.svg" alt="Android 10 and newer">
  </p>
</div>

Daylens helps you understand how you spend time on your Android device. Usage history stays on the device by default. An optional cloud sync feature enables a device screen time leaderboard.

<p>
  <img src="landing-page/assets/daylens-today.webp" width="150" alt="Today dashboard with screen time and hourly activity">
  <img src="landing-page/assets/daylens-app-usage.webp" width="150" alt="Android app usage list">
  <img src="landing-page/assets/daylens-analytics.webp" width="150" alt="Weekly screen time analytics">
  <img src="landing-page/assets/daylens-leaderboard.webp" width="150" alt="Optional device leaderboard">
</p>

## Features

- **Daily dashboard** for screen time, hourly activity and unlocks.
- **App usage** with per-app sessions, trends and customizable categories.
- **Analytics** for daily, weekly and monthly usage trends.
- **Local storage** using Room and DataStore, with cloud upload off by default.
- **Optional leaderboard** for devices that explicitly enable cloud sync.

## Install

1. Download `daylens-android.apk` from the [latest GitHub release](https://github.com/lakshaykamat/daylens/releases/latest).
2. Install it on Android 10 or newer. Android may ask you to allow installs from the app used to open the APK.
3. Open Daylens and grant **Usage Access** in Android settings.

Cloud sync is optional. Review the consent dialog in **Settings → Cloud sync** before enabling it.

## Develop locally

### Android

Install Android Studio, the Android SDK and a JDK compatible with the Gradle wrapper. From the repository root, run

~~~powershell
Set-Location android
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
~~~

The debug APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`. Open `android/` in Android Studio to run on a device or emulator.

### API

The optional NestJS API requires Node.js 22.16 or newer and MongoDB. From the repository root, run

~~~powershell
Set-Location server
Copy-Item .env.example .env
# Set MONGODB_URI, MONGODB_DB and a random API_TOKEN of at least 32 characters in .env.
npm ci
npm test
npm start
~~~

See [Cloud sync and API setup](docs/cloud-sync.md) for configuration, data fields and security limitations. Keep credentials out of Git.

### Website

Open `landing-page/index.html` in a browser. To validate search metadata and local assets, run

~~~powershell
python landing-page/scripts/check-seo.py
~~~

The [GitHub Pages workflow](.github/workflows/landing-page.yml) checks and deploys the static site from `main`. See [Website and SEO](docs/website.md) for deployment and indexing notes.

## Repository guide

| Path | Purpose |
| --- | --- |
| [android/](android/) | Kotlin Android app, Jetpack Compose UI and tests |
| [server/](server/) | NestJS API and MongoDB integration |
| [landing-page/](landing-page/) | Static website, assets and SEO checks |
| [docs/](docs/) | Architecture, tracking behavior and cloud setup |

## Documentation

- [Architecture and tracking](docs/architecture.md) explains session reconstruction, storage and project structure.
- [Cloud sync and API setup](docs/cloud-sync.md) covers consent, uploads, deployment and tests.
- [Release guide](docs/releases.md) covers signed APK builds and publishing.
- [Security](SECURITY.md) describes the shared-token limitations and vulnerability reporting.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for development checks and pull request guidance. Use the [issue tracker](https://github.com/lakshaykamat/daylens/issues) for bugs and feature requests.

## License

Daylens is available under the [MIT License](LICENSE).

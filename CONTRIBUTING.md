# Contributing to Daylens

Thanks for helping improve Daylens. Bug reports, documentation improvements and code contributions are welcome.

## Report an issue

Search the [issue tracker](https://github.com/lakshaykamat/daylens/issues) first. For bugs, include the app version, Android version, steps to reproduce, and expected and actual behavior. Remove device identifiers and private usage history from logs and screenshots. See [SECURITY.md](SECURITY.md) for vulnerabilities.

## Develop and test

Follow the local setup in [README.md](README.md). Before opening a pull request, run the checks relevant to your changes.

~~~powershell
# From android/
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug

# From server/
npm test

# From the repository root
python landing-page/scripts/check-seo.py
~~~

For UI changes, run the Android instrumented tests on a device or emulator when available. Cloud integration tests require a disposable MongoDB instance. See [cloud setup](docs/cloud-sync.md).

## Pull requests

Keep changes focused and explain the user-facing impact. Include tests for behavior changes and screenshots for visual changes when useful. Never commit credentials, signing keys, local configuration or personal usage data.

By contributing, you agree that your contributions are distributed under the [MIT License](LICENSE).

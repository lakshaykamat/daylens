# Release guide

## Prepare a signed APK

Keep the release keystore and signing properties in `android/keystore/` locally. These files are excluded from Git. Back up the keystore and its credentials securely. Updates must use the same signing key.

Update `versionCode` and `versionName` in `android/app/build.gradle.kts`. From `android/`, build the public release without cloud credentials.

~~~powershell
.\gradlew.bat :app:assembleRelease -PdaylensPublicRelease=true
~~~

The APK is written to `app/build/outputs/apk/release/app-release.apk`. Verify the signature and test installation and upgrade on a device before publishing.

## Publish

Create a GitHub release for the version and attach the APK as `daylens-android.apk`. The website links to the latest release asset under that name. Include release notes and verify the download after publishing.

For a trusted cloud-enabled build, follow [Cloud sync and API setup](cloud-sync.md). Build-time tokens can be extracted from the APK.

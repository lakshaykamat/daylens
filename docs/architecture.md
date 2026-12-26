# Architecture and tracking

## Tracking and privacy

Screen time measures the device's interactive screen intervals, which can include the lock screen and launcher. App time measures reconstructed foreground activity separately. Unlocks are counted from keyguard dismissal events. Foreground tracking uses the most recently resumed app, so simultaneous multi-window use is attributed to one app at a time. Adjacent activities in the same app can be merged across a handoff of up to one second.

Events are reconstructed with a lookback, split at local midnight and stored in Room. A session spanning midnight contributes time to both days and counts as a start only on its first day. The initial import and recovery after a gap use up to seven days of system events, subject to Android's event retention. Missing events can make historical totals incomplete. Screen time and summed app time can differ.

WorkManager periodically refreshes usage. Android may delay work due to power management, force stops or permission changes.

Room stores usage and app rules. DataStore holds preferences and a cutoff retained for installations that previously cleared history. Backup is disabled. Cloud upload is off by default.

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

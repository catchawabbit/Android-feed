# Your Feed

A personal left-swipe page for a Pixel, replacing Google Discover with your own data:
calendar, messages, email, tasks, travel, teams, stocks, screen time and widgets.
Kotlin, Jetpack Compose, Material 3. Android 12 or newer.

- Design prototype: https://claude.ai/artifact/XY4KpTAQLHCZmqWtaaJZmb
- Build plan: https://claude.ai/artifact/XKMscA3kZLVVsgiyQbfuh8

## Install on the phone

1. Open this repository's **Releases** and tap the newest `YourFeed-N.apk`.
2. Tap **Install**. The first time, Android asks to allow installs from your browser or the GitHub app.
3. Install **Lawnchair** (https://github.com/LawnchairLauncher/lawnchair/releases) and set it as your home app.
4. Lawnchair only lists approved feed apps. In the app drawer search, type `/lawnchairdebug`, open the
   debug menu (spanner icon in Home settings) and turn on `pref_ignoreFeedWhitelist`.
5. Home settings → **Feed provider** → **Your Feed**, then swipe right on the home screen.

### Two versions

Each release has two files with the same app inside:

- `YourFeed-N.apk` installs from the phone's browser. It has everything except chat messages and
  music controls.
- `YourFeed-Full-N.apk` adds those two, which need notification access. Google Play Protect blocks
  apps with notification access when they are installed from a browser or file manager, even with
  scanning turned off, so install this one with Obtainium or `adb install`. It installs over the
  standard version and keeps its settings.

Every push builds a new release (see `.github/workflows/build.yml`). Builds are signed with
the same debug key (`app/debug.keystore`), so each one installs over the last.

## How it works

| Part | Where |
| --- | --- |
| Launcher connection (Lawnchair binds to it) | `overlay/FeedOverlayService.kt` |
| Feed window over the launcher, swipe and back handling | `overlay/OverlayWindow.kt`, `overlay/OverlayRootView.kt` |
| Compose lifecycle for a window that is not an Activity | `overlay/OverlayLifecycleOwner.kt` |
| Launcher interface (method order must not change) | `aidl/com/google/android/libraries/launcherclient/` |
| Sections, order and visibility | `feed/FeedRegistry.kt`, `feed/FeedSettings.kt` |
| Feed UI | `feed/FeedScreen.kt` |
| Material 3 theme, grouped tiles | `ui/Theme.kt`, `ui/Tiles.kt` |

## Stages

- **Stage 0 (this build):** overlay in Lawnchair, theme, feed engine, placeholder sections.
- **Stage 1:** phone data (calendar, messages, media, weather, screen time, photos, news, widgets, search, edit mode).
- **Stage 2:** Gmail, Outlook, To Do, Keep reminders.
- **Stage 3:** commute, travel, packages, teams, stocks.

## Credits

Google Sans Flex is licensed under the SIL Open Font License 1.1 and is bundled from Google Fonts.

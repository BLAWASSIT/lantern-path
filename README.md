# Lantern Path

A one-line logic puzzle for Android. Drag a single line from the glowing lantern
through every lantern on the board, each exactly once. Lanterns with an arrow
(from level 16) must be left in the arrow's direction.

- Endless levels: every level is generated from its number, so all players get the same puzzles.
- Daily puzzle with a streak.
- Hints continue from where you are (3 free, +3 per rewarded video).
- Interstitial ad every 3 levels after level 6; one-time "Remove ads" purchase (`remove_ads`).

## Build

GitHub Actions builds every push to `main` (see `.github/workflows/build.yml`) and
uploads a debug APK and a release AAB as artifacts. Locally, open the folder in
Android Studio, or run `./gradlew assembleDebug`.

## Before publishing

| What | Where |
| --- | --- |
| Real AdMob ids | Repo secrets `ADMOB_APP_ID`, `ADMOB_INTERSTITIAL_ID`, `ADMOB_REWARDED_ID` (release builds only; debug always uses Google's test ids) |
| Upload key | Repo secrets `LP_KEYSTORE_BASE64`, `LP_KEYSTORE_PASSWORD`, `LP_KEY_ALIAS`, `LP_KEY_PASSWORD` |
| Remove ads product | Play Console > Monetize > Products > One-time product id `remove_ads` |
| Package name | `com.lanternpath.game` in `app/build.gradle.kts` (cannot change after the first upload) |

## Code map

- `app/src/main/java/com/lanternpath/game/engine/` puzzle rules, level generator and hint solver (pure Kotlin, unit-tested)
- `BoardView.kt` drawing and touch input
- `GameActivity.kt`, `MainActivity.kt` screens
- `Ads.kt` consent form, ads SDK, interstitial and rewarded ads
- `Billing.kt` the Remove ads purchase

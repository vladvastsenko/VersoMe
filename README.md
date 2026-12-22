# VersoMe

**Discover your other selves.**

Original entertainment collectible-character quiz app by Vladi MTV. Native Android (Kotlin / Jetpack Compose), package `fi.vladi.versome`. Characters, quizzes and statistics are fictional, not psychological assessments.

## 0.2.0 development prototype

- Three playable worlds: Aliens, Future robots, Wizards.
- Twelve original character profiles, 36 questions, 144 answers (English and Russian).
- Stable, answer-based matching with an explicit rarity fit gate; no lottery.
- Local Room history and collection, DataStore settings and resumable quiz.
- Internet required to start a new test; a started test and saved collection remain accessible.
- Test AdMob IDs, UMP consent, adaptive banner and interstitial at a post-result transition; release explicitly blocked.
- Twelve original bundled WebP portraits, each independent of localized text.
- Full PNG card export, social 1080 × 1350 and story 1080 × 1920 layouts; native gallery save on Android 10+, document picker on Android 8/9, native sharing and optional user-name removal.
- Versioned local collection/history JSON backup; validate and confirm before merging, never overwrite existing result IDs. Preferences and unfinished tests are not included.
- Character of the day, collection and rarity statistics, eight achievements, comparison and fictional compatibility stories. These derive from the local catalog and history.
- Further artwork, 25 languages, remaining worlds, rewarded cosmetics and store materials are release work, not implemented in this prototype.

## Build

JDK 17, Android SDK 36, Gradle 8.13:
```
python3 scripts/validate_catalog.py
gradle :app:testDebugUnitTest :app:assembleDebug
```

GitHub Actions runs the catalog audit, unit tests and debug build and uploads test APK and reports. Release build deliberately fails until production readiness review. Never add private signing keys to Git.

See [development roadmap](docs/roadmap.md).

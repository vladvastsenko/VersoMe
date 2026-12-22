# VersoMe

**Discover your other selves.**

Original entertainment collectible-character quiz app by Vladi MTV. Native Android (Kotlin / Jetpack Compose), package `fi.vladi.versome`. Characters, quizzes and statistics are fictional, not psychological assessments.

## 0.1.0 development prototype

- Three playable worlds: Aliens, Future robots, Wizards.
- Twelve original character profiles, 36 questions, 144 answers (English and Russian).
- Stable, answer-based matching with an explicit rarity fit gate; no lottery.
- Local Room history and collection, DataStore settings and resumable quiz.
- Internet required to start a new test; a started test and saved collection remain accessible.
- Test AdMob IDs, UMP consent, adaptive banner and interstitial at a post-result transition; release explicitly blocked.
- Twelve original bundled WebP portraits, each independent of localized text. Further artwork, export, backup/restore, 25 languages, remaining worlds and store materials are release work, not implemented in this prototype.

## Build

JDK 17, Android SDK 36, Gradle 8.13:
```
python3 scripts/validate_catalog.py
gradle :app:testDebugUnitTest :app:assembleDebug
```

GitHub Actions runs the catalog audit, unit tests and debug build and uploads test APK and reports. Release build deliberately fails until production readiness review. Never add private signing keys to Git.

See [development roadmap](docs/roadmap.md).

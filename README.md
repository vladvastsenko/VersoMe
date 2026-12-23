# VersoMe

**Discover your other selves.**

Original entertainment collectible-character quiz app by Vladi MTV. Native Android (Kotlin / Jetpack Compose), package `fi.vladi.versome`. Characters, quizzes and statistics are fictional, not psychological assessments.

## 0.14.0 development prototype

- Eight playable worlds: Aliens, Future robots, Wizards, Superheroes, Supervillains, Mythical creatures, Fantasy realms, Space travelers.
- 62 original character profiles, 186 questions, 744 answers (English, Finnish and Russian).
- Stable, answer-based matching with an explicit rarity fit gate; no lottery.
- Local Room history and collection, DataStore settings and resumable quiz.
- Internet required to start a new test; a started test and saved collection remain accessible.
- Test AdMob IDs, UMP consent, adaptive banner and interstitial at a post-result transition; release explicitly blocked.
- 62 original bundled WebP portraits and sixteen original world scenes; all independent of localized text.
- Full PNG card export, social 1080 × 1350 and story 1080 × 1920 layouts; native gallery save on Android 10+, document picker on Android 8/9, native sharing and optional user-name removal.
- Versioned local collection/history JSON backup (v4, reads v1/v2/v3); favorites and saved adventures included. Optional saved appearance and per-card appearance snapshots, explicit opt-in on export and restore, never include the original photo or overwrite existing results/remembered appearance. Unfinished tests and other settings are not included.
- Character of the day, collection and rarity statistics, eight achievements, comparison and fictional compatibility stories. Collection browser supports unopened mystery cards, favorites, world/rarity filtering, search and sorting, paginated history and localized dates. Return to the previous quiz question while the test is unfinished; session is saved after every edit.
- Avatar Studio: optional in-memory front camera capture (CameraX), system photo picker, bundled on-device ML Kit, 11 manual artistic face controls and eight style selectors. Eight world-specific original procedural 2.5D portrait rigs; customizable bust preview, result/history/comparison/PNG use the same scene snapshot. Optional remembered profile, erase appearance without erasing results, non-destructive Room migration and optional v2 backup snapshots. Existing stock portraits remain unchanged. Actual device/camera and visual QA, more detailed bespoke rig assets, poses and comics remain release work. See [avatar architecture](docs/avatar-architecture.md).
- Central typed localization keys for all app-owned UI, avatar controls, achievements and card export (878 messages); complete EN/FI/RU UI dictionaries and all 1,372 catalog text fields per language. Stable per-content-ID overlays support 25 target locales; EN/FI/RU are selectable in the development build. Other languages remain unavailable until their complete translations pass the [completeness gate](docs/localization.md). Finnish language and export layout require device testing and native-language review.
- Illustrated Adventures: five shared branching quests (four main, one unlockable secret), three linked Tomorrow Files adventures and eight standalone world-specific quests (three or four decisions, four or five panels, three alternate endings each). Play as an unlocked stock or personalized character, continue a saved quest offline, read and export the completed comic as a PNG or a PDF book. The world-specific stories include earned-item/companion-gated extra panels, while the Between Worlds series tracks completed episodes, 24 shared ending rewards (21 items and three companions) plus three world-specific collectible items per result, adventure level and a secret chapter unlocked by specific past endings for each exact result; a collected PDF volume includes the latest completed version of each chapter, with A4 cover, contents for multiple chapters, page numbers and intact panel pagination. Local database and v7 backup persist choice IDs, the source result reference and new finish timestamps; no additional illustrations or AI calls. See [quest architecture](docs/adventures.md).
- The Tomorrow Files: three sequential cross-world quests unlocked by previous completions, two reward-dependent branches per chapter, 48 new structural paths and nine unique ending collectibles. Existing scenes are reused as cross-world locations, and a one-tap campaign book preset collects the latest completed chapters in narrative order. A campaign completion medal is earned by the same saved hero.
- Personal comic book editor: select up to six archived completed adventures for the same saved hero, including alternate endings, reorder chapters, enter a title, choose any scene for the cover and one of three palettes, preview the actual PDF cover, and save/share the A4 book. Explicitly save the draft to edit it later; backups v7 include all independently saved books and retain existing local editions on restore. Existing single-story and automatic series export remain available.
- My Books: native Android library accessible from the home screen and an exact hero’s adventures. Search by book title or hero, create and copy independent editions, read archived paths frame by frame, jump between chapters, edit or share PDF, and confirm book deletion. Adventures referenced by any saved book are protected from deletion. Existing v0.10 drafts keep their identities through Room migration 5→6; earlier collection backups remain readable.
- Personal hero journal: open a saved character from My Heroes, a result card or Adventures; view its level, badges, items, companions, story history and personal books, resume an unfinished quest or start a recommended unlocked quest. Progress is derived from the exact saved result ID and existing archive; no extra database table or new art.
- Interactive multiverse map: tap eight worlds, select the exact saved hero, inspect 16 locations and actual traversed or available cross-world links, open an eligible story, resume it or read a completed path. Locked routes explain story prerequisites. Campaign scenes provide travel between worlds; the map does not fabricate routes or change existing quest restrictions. No new artwork or database migration.
- Daily featured adventure, rotating Monday–Sunday weekly mission, unique daily/weekly stamps, 13 new story/calendar medals on top of the original eight collection achievements. Calendar progress is derived from completed paths and device-local finish dates; missed days do not remove stamps. No account or remote clock. Old completed stories with no reliable finish date retain story rewards and achievements.
- Further artwork, the remaining 22 languages and worlds, rewarded cosmetics and store materials are release work, not implemented in this prototype. Future art packs must follow the [appearance diversity requirements](docs/appearance-diversity.md); the existing illustrations are unchanged.

## Build

JDK 17, Android SDK 36, Gradle 8.13:
```
python3 scripts/validate_catalog.py
python3 scripts/validate_localization.py
gradle :app:testDebugUnitTest :app:assembleDebug
```

GitHub Actions runs the catalog and localization audits, unit tests and debug build and uploads test APK and reports. Release build deliberately fails until production readiness review. Never add private signing keys to Git.

See [development roadmap](docs/roadmap.md).

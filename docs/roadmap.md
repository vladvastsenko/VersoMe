# Agreed product roadmap

VersoMe is a free, purely fictional entertainment app by Vladi MTV; no registration, paid tiers, custom backend, Firebase or runtime AI generation. New quizzes require validated Internet access; lack of an ad never blocks gameplay. Local history and already-started tests are preserved offline.

## Content

Target: 12 worlds × 10 original characters = 120 cards; at least 30 questions per world. Four answer options, balanced 7–12-question sessions; current development catalog uses 10 out of 12. Planned worlds: aliens, superheroes, supervillains, robots, mythic creatures, fantasy heroes, space travelers, post-apocalypse, wizards, space pirates, time travelers, spirits. 0.5.0 includes aliens, robots, wizards, superheroes, supervillains, mythics, fantasy and space travelers (62 characters, 186 questions), EN/RU only.

Rarity thresholds are provisional: legendary requires an especially close profile; epic and rare have looser thresholds; common is always eligible. No ads or payments are needed to open any ordinary collection character. Use deterministic fit checks and simulations when introducing new packs.

Each full character contains a stable ID, translated type/origin/biography/power/strength/weakness/mission, game statistics, rarity, and original pre-rendered artwork. Artwork must not incorporate localized text; render cards programmatically. PNG export (full, social, story), gallery save and Android share sheet, user-name opt-out and subtle vladi.fi branding are implemented in 0.2.0; verify on real devices, upgrade portrait resolution before release.

## Remaining release gates

- Original portraits and universe artwork (no existing franchise characters), app icon, welcome artwork, result animations and promo materials. 62 original WebP character portraits and sixteen world scenes are integrated; remaining worlds and promotional artwork are pending. New portrait sheets have 512 × 512 cells; higher-resolution art and layered rigs remain release work. Follow the [appearance diversity requirements](appearance-diversity.md) for all future art packs; diversity review of the existing stock illustrations is a release gate.
- Remaining 4 worlds, expand initial 3 packs to 10 characters and 30 questions each, complete card sets, balanced questionnaire bank, further algorithm tuning.
- Daily character, comparison, fictional compatibility stories, achievements, collection statistics and per-world set-completion achievement implemented in 0.2.0. 0.5.1 adds mystery/collected/favorite filters, search/sort, per-world progress, paginated history and return to the previous question. Further themed sets and device UI testing remain.
- Versioned portable collection/history backup and merge restore using user-selected JSON files, validation before applying changes, no automatic cloud backup. 0.5.1 adds schema v3 with favorite IDs and optional saved appearance; 0.6.0 adds v4 saved adventures; restores v1/v2/v3, does not overwrite existing cards or remembered appearance and requires explicit personal appearance restore. Device verification and other settings backup remain.
- Localize complete content and UI: EN FI RU ET SV NO (nb) DA IT FR ES DE PL LT LV NL PT CS SK HU RO BG HR SL EL UK. Language fallback to EN; manual selection; preserve independent stable IDs, check length and humor. Only fully translated languages are selectable. 0.5.2 adds typed UI/export keys, a dropdown language picker, per-ID catalog overlays and an automated completeness gate. 0.5.3 completes and enables Finnish (274 UI messages, 1,372 game texts); EN/FI/RU active. Native-language review and device checks pending. See [localization](localization.md).
- Production Google AdMob app/banner/interstitial IDs; voluntary rewarded cosmetic extras if added. UMP privacy options, test ads in debug. Banners separated from interactions; no fullscreen during quiz, at launch/exit or before result. Initial frequency cap two completions + minimum 120 seconds. No eligibility based on ad loading/consent.
- Store privacy policy and Data safety declarations including advertising SDK, accurate target-audience assessment and IARC, current Play policy audit, website and instructions on vladi.fi/versome, 25-language store listing, phone/tablet screenshots, signed AAB and APK via CI using repository secrets.
- Test process death, resume, rotation/foldables, malformed backup, all device sizes, online/offline transitions, translations, no-fill and consent denial. Publication is prohibited until these gates are complete.
- iOS later: same immutable data/illustration catalog, native SwiftUI.

## Adventures and comics

0.6.0 adds two playable original branching stories with three decisions, four illustrated scenes and three endings per quest. Every unlocked character is eligible; existing source art and avatars are composited with existing world scenes. Completed comics can be viewed, saved and shared as PNG. See [quest architecture](adventures.md). 0.6.1 adds the third quest, ordered series progress and A4 multi-chapter PDF export (cover, contents, page numbers, native save and share). Later content expansion, unique action poses, more locations and narrative art are still planned.

## Personal appearance and comics

Optional on-device selfie or gallery analysis is now part of the product scope; standard cards remain available. Quiz identity and appearance are separate. See [avatar architecture](avatar-architecture.md) for the versioned artistic controls, Android/Swift boundaries, privacy lifecycle, layered rigs, result snapshot storage, editor and future comics. 0.5.0 builds on in-memory CameraX capture, system photo picker, editable Appearance controls, eight thematic front-facing bust rigs, saved reusable profile, per-result scene snapshots, optional backup and PNG export. Phone/tablet visual quality, permissions, camera behavior, migration and likeness must be verified on devices. Bespoke costume art, richer rigs, pose and expression packs and comics are later work.

0.7.0 adds two more quests (one secret), achievement-based story level, inventory, three companions, gated secret chapter, reward epilogues in PNG/PDF, and up to five chapters per book. Art creation remains paused.

0.8.0 introduces eight world-specific stories with item/companion-gated extra scenes, unique trophies and standalone four- or five-panel comics in PNG and PDF. No new visual resources.

0.9.0 adds local calendar missions, daily/weekly stamps, 13 new story/calendar badges, completion timestamp migration and backup v5. User progress remains local and no new illustrations are created.

0.10.0 adds the personal comic book editor, three cover palettes, a cover preview from the PDF renderer, local draft storage and backup schema 6. No new artwork.

0.11.0 adds My Books, independent saved volumes, native frame-by-frame reading, searchable library, copy/edit/delete, protected archived adventures, migration 5→6 and backup schema 7.

0.12.0 adds the three-chapter Tomorrow Files campaign, reward-specific branches, reused cross-world scene locations, nine rewards, campaign medal and a one-tap editable campaign book. No database or backup format change.

0.13.0 adds My Heroes and a personal journal for each saved result: profile, scoped progress, achievements, inventory, history, resume, suggested quest and book library. No new graphics or database schema changes.

0.14.0 adds the native interactive multiverse map: exact-hero discovery and actual/available route links, gated location details and start/resume/archive navigation. It projects the existing 16 adventures, not a new free-roaming world engine. No new art or schema changes. Future route stories can extend the graph automatically.

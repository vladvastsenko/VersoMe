# Agreed product roadmap

VersoMe is a free, purely fictional entertainment app by Vladi MTV; no registration, paid tiers, custom backend, Firebase or runtime AI generation. New quizzes require validated Internet access; lack of an ad never blocks gameplay. Local history and already-started tests are preserved offline.

## Content

Target: 12 worlds × 10 original characters = 120 cards; at least 30 questions per world. Four answer options, balanced 7–12-question sessions; current development catalog uses 10 out of 12. Planned worlds: aliens, superheroes, supervillains, robots, mythic creatures, fantasy heroes, space travelers, post-apocalypse, wizards, space pirates, time travelers, spirits. The initial prototype implements aliens, robots, wizards and EN/RU only.

Rarity thresholds are provisional: legendary requires an especially close profile; epic and rare have looser thresholds; common is always eligible. No ads or payments are needed to open any ordinary collection character. Use deterministic fit checks and simulations when introducing new packs.

Each full character contains a stable ID, translated type/origin/biography/power/strength/weakness/mission, game statistics, rarity, and original pre-rendered artwork. Artwork must not incorporate localized text; render cards programmatically. PNG export (full, social, story), gallery save and Android share sheet, user-name opt-out and subtle vladi.fi branding are implemented in 0.2.0; verify on real devices, upgrade portrait resolution before release.

## Remaining release gates

- Original portraits and universe artwork (no existing franchise characters), app icon, welcome artwork, result animations and promo materials. Twelve initial original WebP character portraits are integrated; remaining worlds and promotional artwork are pending.
- Remaining 9 worlds, complete card sets, balanced questionnaire bank, further algorithm tuning.
- Daily character, comparison, fictional compatibility stories, achievements, collection statistics and per-world set-completion achievement implemented in 0.2.0. Further collection sets and polish remain.
- Versioned portable collection/history backup and merge restore using user-selected JSON files, validation before applying changes, no automatic cloud backup. Device verification and optional settings backup remain.
- Localize complete content and UI: EN FI RU ET SV NO (nb) DA IT FR ES DE PL LT LV NL PT CS SK HU RO BG HR SL EL UK. Language fallback to EN; manual selection; preserve independent stable IDs, check length and humor. Only translated languages are selectable.
- Production Google AdMob app/banner/interstitial IDs; voluntary rewarded cosmetic extras if added. UMP privacy options, test ads in debug. Banners separated from interactions; no fullscreen during quiz, at launch/exit or before result. Initial frequency cap two completions + minimum 120 seconds. No eligibility based on ad loading/consent.
- Store privacy policy and Data safety declarations including advertising SDK, accurate target-audience assessment and IARC, current Play policy audit, website and instructions on vladi.fi/versome, 25-language store listing, phone/tablet screenshots, signed AAB and APK via CI using repository secrets.
- Test process death, resume, rotation/foldables, malformed backup, all device sizes, online/offline transitions, translations, no-fill and consent denial. Publication is prohibited until these gates are complete.
- iOS later: same immutable data/illustration catalog, native SwiftUI.

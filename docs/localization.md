# Localization workflow

The language registry in `game/Languages.kt` lists all 25 planned locales with native names, ordered for the settings menu. Norwegian Bokmål is `nb`; `no` normalizes to `nb`. Unsupported or incomplete device locales select English. Enable a locale only once all UI and game content is complete and reviewed. UI and catalog language are selected together.

## UI strings

- `i18n/TextKey.kt` defines stable typed message identifiers plus the number of arguments.
- `app/src/main/assets/i18n/<locale>.json` provides messages for menus, questions' navigation, settings, Avatar Studio, backup dialogs, collection achievements and card exports.
- Use `tr(lang, TextKey.HELLO_2, name)` in Kotlin; numbered tokens `{0}`, `{1}` may be reordered in translation. Keep every argument and never add braces or format specifiers. Substitution treats user-supplied values as literal text.
- Preserve the VersoMe name and original character names; translate humor idiomatically, not word-for-word.

## Catalog content

English and Russian remain embedded in catalog.json; other translations can live in `app/src/main/assets/catalog-i18n/<locale>.json`. A translation overlay is a flat mapping from stable IDs to text:

- `aliens.title`: universe title.
- `alien-ziblo.type`, `.origin`, `.biography`, `.power`, `.strength`, `.weakness`, `.mission`: profile fields.
- `aliens-q01.text` and `aliens-q01-a1.text`: question and answer text.

Translation-only changes must not change catalog version, identifiers, rarity, trait vectors or answer weights. Existing results and sessions must still resolve by stable IDs. Do not duplicate conflicting translations in both the catalog and overlays.

## Audit

Run `python3 scripts/validate_localization.py` from the repository root. CI checks the registry, duplicates, unknown or unused keys, nonblank text, placeholder contracts and complete coverage for every enabled locale. Runtime also validates loaded packs. Draft packs may be incomplete while their locale remains disabled. When adding a world or interface message, keep every currently enabled locale complete.

Current state: EN/FI/RU active in development. All three cover 371/371 UI, adventure and book messages and 1,372/1,372 catalog fields for eight playable worlds. Finnish translations are prepared; native-language review, long-string layout, real-device language switching, and PNG export verification are still required before publication.

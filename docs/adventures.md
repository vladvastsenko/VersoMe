# Adventures: interactive stories and personal comics

## Playable prototype (0.6.1)

From the home menu or a revealed character, open Adventures. Pick an unlocked character (a specific personalized result is also accepted). Choose **The Misaddressed Portal**, **The Missing Star** or **The Map of Tomorrow**. These form the optional Between Worlds series, with a recommended episode order and progress for the exact saved result. Each quest has three decision points with two choices each, a four-panel story and three reachable conclusions. Different paths select different intermediate scenes and endings. There is no correct answer or forced failure; all conclusions have a humorous reward in the story.

Each scene shows an illustration, narration and clearly labeled actions. Current art is drawn from the existing eight world packs (two locations each) and either the stock character illustration or the source result's personal avatar. The panel compositor varies framing, location and portrait placement. It does NOT generate new images or depict full-body actions; the story describes actions in captions. This is a functional visual prototype using existing artwork while new illustration work is paused.

Completed quests open a readable comic with four scene panels and selected actions. Individual episodes or the completed episodes of a single character result may also be exported as a multi-page A4 PDF book. Export as PNG to the gallery (Android 10+), document picker (Android 8/9) or system share sheet. Export may omit a personalized avatar and use stock art instead. Branding is included. No name or selfie is inserted automatically. The same panel scene descriptor drives the screen and export.

## Persistence and branching
- Quest definitions are versioned, immutable IDs in QuestEngine; trace rebuilds panels from stable choice IDs. Never reuse IDs for incompatible branches. Adding a quest does not modify quiz identity or existing scores.
- Quest runs reference the precise previously saved result, not a separate face record or raw photo. Room migration 2→3 adds only quest_runs; the original results table is not modified. A conditional update against the prior choice path makes repeated taps safe.
- Each decision is persisted before returning control. After app restart, open Adventures and select an unfinished run. A new playthrough is a new archive entry; confirmation is required for deletion.
- New quests require validated internet like new tests; saved and in-progress adventures can be read/continued offline. No ads interrupt decisions; no runtime generation API.
- Backup v4 includes quest paths and linked result IDs, with old v1–v3 archives supported. Import validates paths and result ownership, merges without replacing existing runs. Personal appearance retains the original explicit backup opt-in; when erased from results, adventures automatically display stock artwork. Existing exported external files cannot be revoked.

## Verification
Unit tests enumerate all eight decision paths per story and require all three endings and all scene nodes to be reachable, every conclusion to have four panels, and invalid paths and actions after completion to fail. Check all existing world assets, serialization and backup. CI also checks all active languages (EN/FI/RU) across the 371 app/quest/book strings.

Real-device checks remain: compare current scene and finished comic across portrait/landscape/tablet, resize/fold, process death after each choice and upgrade from 0.5.3, try personalized and stock results, remove personal appearance, save/share PNG and restore backups. Review all translations. Future: more stories, quest selection by world, inventory, more poses and action-specific illustrations, richer dialogue and comic layouts. Any future character art must follow appearance-diversity.md.

## Series and PDF book (0.6.1)
- QuestSeries derives the next recommended episode and progress from the existing result/quest archive. No new database migration or duplicated face parameters. Chapters remain independently playable; completing a replay does not destroy an earlier version. The collected book selects the latest-started completed run for each episode, in series order, for the exact saved result ID. Other endings can still be exported individually.
- ComicBookRenderer uses Android PdfDocument with A4 point dimensions, original localized captions and selected actions, existing QuestIllustration scenes, a cover, contents for multi-chapter volumes, and numbered pages. Measured panel heights are packed without splitting panels or truncating captions; one or two panels per page depending on localized text. The original PNG export remains unchanged.
- Storage Access Framework saves PDF on all supported Android versions. The complete PDF is generated in temporary app-private cache before copying, and sharing uses a PDF MIME type with temporary FileProvider read permission. No photo, new signing keys, server, cloud sync or image-generation API. Selected output locations and share recipients are controlled by the user.
- The book export has its own avatar opt-out. It includes the fictional character name, not a real user name. Selection of chapters and language is checked on return from the document picker.
- Unit tests cover series selection, exclusion of unfinished/wrong-result runs, replay preference, chapter consistency, and pagination order/bounds. Native PDF page rendering, actual file readability, page layout, save/share and printer behavior still require Android device verification.

# Adventures: interactive stories and personal comics

## Playable prototype (0.6.0)

From the home menu or a revealed character, open Adventures. Pick an unlocked character (a specific personalized result is also accepted). Choose **The Misaddressed Portal** or **The Missing Star**. Each quest has three decision points with two choices each, a four-panel story and three reachable conclusions. Different paths select different intermediate scenes and endings. There is no correct answer or forced failure; all conclusions have a humorous reward in the story.

Each scene shows an illustration, narration and clearly labeled actions. Current art is drawn from the existing eight world packs (two locations each) and either the stock character illustration or the source result's personal avatar. The panel compositor varies framing, location and portrait placement. It does NOT generate new images or depict full-body actions; the story describes actions in captions. This is a functional visual prototype using existing artwork while new illustration work is paused.

Completed quests open a readable comic with four scene panels and selected actions. Export as PNG to the gallery (Android 10+), document picker (Android 8/9) or system share sheet. Export may omit a personalized avatar and use stock art instead. Branding is included. No name or selfie is inserted automatically. The same panel scene descriptor drives the screen and export.

## Persistence and branching
- Quest definitions are versioned, immutable IDs in QuestEngine; trace rebuilds panels from stable choice IDs. Never reuse IDs for incompatible branches. Adding a quest does not modify quiz identity or existing scores.
- Quest runs reference the precise previously saved result, not a separate face record or raw photo. Room migration 2→3 adds only quest_runs; the original results table is not modified. A conditional update against the prior choice path makes repeated taps safe.
- Each decision is persisted before returning control. After app restart, open Adventures and select an unfinished run. A new playthrough is a new archive entry; confirmation is required for deletion.
- New quests require validated internet like new tests; saved and in-progress adventures can be read/continued offline. No ads interrupt decisions; no runtime generation API.
- Backup v4 includes quest paths and linked result IDs, with old v1–v3 archives supported. Import validates paths and result ownership, merges without replacing existing runs. Personal appearance retains the original explicit backup opt-in; when erased from results, adventures automatically display stock artwork. Existing exported external files cannot be revoked.

## Verification
Unit tests enumerate all eight decision paths per story and require all three endings and all scene nodes to be reachable, every conclusion to have four panels, and invalid paths and actions after completion to fail. Check all existing world assets, serialization and backup. CI also checks all active languages (EN/FI/RU) across the 332 app/quest strings.

Real-device checks remain: compare current scene and finished comic across portrait/landscape/tablet, resize/fold, process death after each choice and upgrade from 0.5.3, try personalized and stock results, remove personal appearance, save/share PNG and restore backups. Review all translations. Future: more stories, quest selection by world, inventory, more poses and action-specific illustrations, richer dialogue and comic layouts. Any future character art must follow appearance-diversity.md.

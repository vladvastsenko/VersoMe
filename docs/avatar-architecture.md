# Personal characters and the future comic system

Accepted product extension (December 22, 2026). Personalization is optional, never a gate for tests or results. The standard fully illustrated collectible cards remain available.

## User flow
1. Select world (also random and character of the day); validate Internet as before.
2. Offer **Take selfie**, **Choose photo**, **Use saved appearance**, **Continue without photo**. Manual-only appearance is available, even if face detection fails. Reusing an existing profile needs an explicit choice.
3. Before photo selection, explain local analysis, removal of temporary image copies, and optional saving of artistic controls. Use the Android system Photo Picker for gallery; use a front-facing camera with a private temporary capture or an in-memory capture. Do not request broad media access. Do not automatically save a photo to Gallery. Cancel and decline are valid.
4. Normalize EXIF orientation, preview an upright photo, bound decoding to 2048 px, reject no/multiple faces, too-small faces, and strong pose. Allow retry/manual-only. Release decoded pixels and delete any app-owned temporary image immediately (including failure, cancel and startup cleanup). Original gallery files are never altered or deleted. A camera app that is not VersoMe may manage its own files; prefer in-app CameraX capture for the production UX.
5. Extract geometry using the **bundled Android ML Kit Face Detection 16.1.7** model. Use count check separately from contours (only the most prominent face has contours). No tracking, classification, demographics, identity or face recognition. Convert transient landmarks into coarse editable artistic controls; discard landmark coordinates, photo URIs and pixels. Do not infer eye/hair/skin color; select these manually as fantasy art choices.
6. Show stylized preview and manual controls for contours/ratios, hairstyle and color, eye color, palette, facial hair, glasses and extras. Confirm and optionally remember the appearance on-device for later worlds. Then run the unchanged quiz.
7. Match character based on answers alone, instantiate personal appearance using rig for that character, and render the same snapshot in result/history/export. No appearance input in QuizEngine, rarity, story or traits.

## Architectural boundaries
- `game/Character`, `QuizEngine`: immutable original card and answer-based story.
- `avatar/Appearance.kt`: versioned portable normalized geometry (11 controls quantized to 0–100 by 5), explicit appearance options, scene IDs independent of quiz. It does not contain pixels, URI, embeddings, face identity, age or sex. Serialization allows transport to Swift later.
- `avatar/FaceGeometry.kt`: pure geometry-to-controls conversion, rejects malformed/missing contour data. Its ephemeral points must never be serialized or logged.
- `avatar/LocalFaceDetector.kt`: Android on-device adapter, accepts an upright bounded bitmap. Capture, EXIF decode, image lifecycle and editor UI are intentionally deferred; the adapter is not yet invoked by production UI.
- Future Apple Vision adapter: VNDetectFaceLandmarksRequest / DetectFaceLandmarksRequest, transform its face-local coordinates into upright pixel coordinates, derive the same normalized controls. Do not share photos between platforms.
- Future Personal Appearance repository (DataStore, explicit remember checkbox, delete/reset), ResultRow nullable immutable `appearanceSnapshot` via non-destructive Room migration, optional session snapshot for resume. Old results have null snapshot -> stock portrait; never mutate old cards when saved appearance changes. Collection stays keyed by character ID; history may have multiple appearances. Allow deleting retained appearance data without deleting quiz results. Extend portable backup with optional versioned snapshots, clearly disclose that artistic controls are included and allow excluding them. Do not include images, raw face points or photo URIs.

## Artwork pipeline: two compatible modes
The 32 current illustrations are fully painted stock portraits, NOT layered face rigs. Keep them for standard cards and comic art direction. Do not simply paste a real photo over a painted face or claim a baked portrait is editable.

For customizable mode, build original, internally consistent 2.5D asset families at sufficient resolution for 1080 px export: human, alien, robot, mythic/creature. Each rig has a normalized coordinate system, face and body anchors, texture masks, lighting direction, a palette and scale limits. Author transparent, overlapping pieces with matching lighting and neutral expressions. Facial shape deformations apply with feature anchors to avoid gaps; separate front/back hair, eyes (iris/sclera/lids), brows, nose, lips, beard, moustache, glasses, costume and optional extras. Nonhuman species use stylized versions of anatomy, never photorealistic face swaps. Reuse an invariant appearance across costumes, expressions, body proportions and scenes. Some designs (robots, mushrooms, etc.) need bespoke compatible face rigs.

Canonical drawing order (implemented as AvatarLayer enum):
background → rear effects → rear hair → body → outfit → neck → head → ears → eyes → eyebrows → nose → mouth → facial hair → front hair → glasses → extra → front effects.

Per-rig manifest: stable rig ID/version, available poses, expression maps, outfit IDs, body & head transforms, feature anchors, path/texture masks, layer order, asset references and fallback to stock portrait. Keep complete pack dependencies local. Renderer takes an AvatarScene (stable character ID, Appearance, rig, pose, outfit, setting, expression), not a photo; same renderer returns bitmap for UI and PNG export. Scene/location artwork is separate from portrait. 0.3.0 adds two location images per new world; they are illustrative backgrounds, not rig textures.

## Later: personal comics
Persist scene descriptors and panel order, not a series of captured selfies. Add localization-independent story IDs, dialogue keys, layout and speech-bubble anchors; produce reusable poses, costumes, locations and expressions through the same rig. Quiz character properties remain the narrative identity; personal appearance controls are never used to infer personality.

## Release verification gates for the feature
- Validate one-face, bad lighting, orientation/mirroring, glasses, occlusion, multiple faces, large/corrupt photos, permission refusal, cancellation/process death, manual-only and photo-free paths.
- Instrumented Android tests verify no uploaded image, no retained app-owned temporary photo, no photo in backup, no raw points in logs; audit camera and photo picker permissions, SDK behavior and privacy/Data safety statements. A locally running model does not imply the unrelated AdMob/UMP SDK has no network traffic.
- Validate appearance serialization bounds, asset coverage & clipping, rig interpolation with extreme settings, deterministic card export and collection restoration after upgrade.
- Test the appearance pipeline independently from quiz; identical responses must yield identical character fit regardless of appearance. Confirm recognizability and artistic polish on consenting real-device testers; geometry-only analysis cannot guarantee likeness. Never represent the feature as identity verification.
- Test iOS parity only after native Swift implementation. Neither camera/editor UI nor layered rendering nor comic creation is shipped in 0.3.0; only portable models, layer order and the bundled local detector foundation are implemented.

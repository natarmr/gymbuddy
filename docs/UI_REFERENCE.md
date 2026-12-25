# UI reference — Trainer Home (ApexForm)

Source: `docs/reference/trainer_home.html` (also kept at repo root as `trainer_home.html`).

## Implementation

- `ui/Theme.kt`: exact light palette, radii/spacing, and typography from the HTML Tailwind config. Mulish and Instrument Sans variable fonts are bundled under `app/src/main/res/font` (SIL OFL 1.1; see `docs/FONTS_OFL.txt`).
- `ui/TrainerHomeScreen.kt`: header with **blank 40×48 dp logo slot** (awaiting user logo), `Today` + current date, two 210 dp dashed-border action cards, selection/status banner, and 2-tab bottom nav (`Trainer` / `Progress`).
- `ui/CameraScreen.kt`: live camera + transparent OpenGL skeleton + HUD, entered via `Record form`.
- `ui/ProgressScreen.kt`: local session stats + redacted diagnostics export.

## Camera-only constraint

The plan requires camera-only input and no video leaving the phone. The `Upload video` card keeps the reference's visual design and copy, but currently launches **local bundle replay** (`video1_knees.json` → synthetic 33-landmark poses) and shows a status banner explaining that v1 is camera-only. External local video decoding can replace replay later if desired, still fully on-device.

# NOTICE / Credits

## Ported domain logic

This repository ports pure Kotlin equivalents of the following files from
[github.com/natarmr/heracles](https://github.com/natarmr/heracles) (MIT License,
Copyright (c) 2026 natarmr; full text in `docs/HERACLES_LICENSE.txt`):

- `repcoach/contract.py` -> `core/model/Contract.kt`
- `repcoach/angles.py` -> `core/angles/AngleMath.kt`
- `repcoach/exercises.py` -> `core/exercises/ExerciseDefinition.kt`, `ExerciseRegistry.kt`
- `repcoach/reps.py` -> `core/reps/RepCounter.kt`, `RepEvent.kt`
- `repcoach/coach.py::local_faults` -> `core/feedback/FormRules.kt`
- `repcoach/metrics.py` (percentile / redaction) -> `data/metrics/`
- `tests/data/video1_knees.json` -> `app/src/test/resources/fixtures/video1_knees.json`

Removed entirely (no LLM grading): all LLM prompts, client code, desktop
capture server, and desktop TTS playback.

## Dependencies

- MediaPipe Tasks Vision (`com.google.mediapipe:tasks-vision`), Apache 2.0 — local on-device inference.
- AndroidX CameraX / Compose / Coroutines — Apache 2.0.
- Sarvam Bulbul TTS — external service used **only** for text-to-speech of the static cue catalogue.

## Fonts

Mulish and Instrument Sans variable fonts (`app/src/main/res/font/`) are
licensed under the SIL Open Font License 1.1; see `docs/FONTS_OFL.txt`.

## Assets policy

No Snapseed/TFLite/Google weights, vendor `.tflite` binaries, `.emd` cascades,
textures, shaders, fonts, strings, or branding are committed. The pose model
(`pose_landmarker_lite.task`) and optional Path A vendor models are gitignored
and referenced via manifest/SHA-256 when added in later phases.

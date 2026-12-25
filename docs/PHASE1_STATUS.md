# Phase 1 — Foundation and pure domain port

## Done

- Standalone Gradle project (`com.heracles.coach`), Kotlin 2.1.20, AGP 8.13.2, Compose, CameraX, coroutines, MediaPipe Tasks Vision declared for Phase 2.
- Pure Kotlin domain with no Android dependencies:
  - `Contract` (33 normalized landmarks, eager validation), `RepState`, `FormVerdict`, `CueId`, `RepFeatures`
  - `AngleMath` (Heracles MediaPipe indices, angle/smoother/window), `OneEuroFilter`
  - `ExerciseRegistry` (squat `VALIDATED`; curl, push-up, press, plank `EXPERIMENTAL`; strictness overrides, aliases)
  - `RepCounter` (hysteresis 125/160, min dwell 3, EMA 0.4, drift, validity) and `PhaseMachine` (HUD phases, first-second standing lean baseline, explicit recalibration, low-confidence pause)
  - `FormRules` (confidence -> depth -> lean -> drift -> tempo), `CueCatalog` (<=10 words, en-IN/hi-IN), `CuePolicy` (1 cue/rep, good every 3rd, cooldown)
  - `AppSettings` (key-free `safeMap()`/`toString()`), `KeyValueStore`, `LatencyStats` (p95/worst), `DiagnosticLog` + `Redactor`, `VoiceSpeaker`
- Minimal Compose foundation screen with exercise status labels, privacy copy, and general-guidance disclaimer.
- JVM tests ported from `test_angles.py`, `test_reps.py`, `test_exercises.py`, `test_alerts.py`, `test_video1.py` plus new policy/settings/diagnostics coverage.
- `video1_knees.json` replay: 681 frames / 678 detections -> 3 completed reps, confirming the last rep ends at the bottom.

## Not yet (later phases)

- Phase 2: CameraX `KEEP_ONLY_LATEST`, `PoseLandmarkerService` with delegate ladder, reusable buffers, dynamic resolution, OpenGL skeleton overlay, replay/mock pose source, optional Path A modules (behind manifest switch, binaries out of git).
- Phase 3: wire live landmarks -> `PhaseMachine` -> `FormRules` -> `CuePolicy` at rep boundaries.
- Phase 4: `CachedSarvamSpeaker`, `SarvamTtsClient`, `WaveCache`, `AndroidTtsSpeaker`, `tools/make_voice_pack.py`.
- Phase 5: on-device benchmarks, instrumentation tests, release artifacts.

## Verification

```bash
./gradlew :app:testDebugUnitTest
```

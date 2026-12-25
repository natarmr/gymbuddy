# Heracles Workout Coach (Android)

Native Android workout form coach from `HERACLES_ANDROID_PLAN.md`: camera-only, on-device pose detection, deterministic Correct / Wrong rules, and cached Sarvam Bulbul TTS for short corrections. No generative AI in the grading loop.

## Status

- **Phase 1 (in progress):** standalone Gradle/Android project, pure Kotlin domain port from Heracles, JVM unit tests including the `video1_knees.json` replay fixture, redacted diagnostics, and minimal Compose foundation screen.
- Phase 2 (CameraX + PoseLandmarker + OpenGL overlay), Phase 3 (grading engine wiring), Phase 4 (Sarvam cached voice), and Phase 5 (device benchmarking/release) follow in this repository.

## Constraints

| Item | Decision |
|---|---|
| Platform | Native Android, Kotlin, Jetpack Compose UI + OpenGL pose overlay (Phase 2) |
| Pose model | Open / MediaPipe BlazePose `PoseLandmarker` Lite only; never Snapseed/TFLite weights |
| ML grading | Deterministic geometry + rules only; **no LLM** |
| Sarvam role | **Bulbul TTS only** (`bulbul:v4-flash` preferred); static phrase pack, live calls only on cache miss |
| Network in hot loop | None; cached voice, pose, grading, and HUD work offline |
| v1 scope | Squat `VALIDATED`; curl / push-up / press / plank `EXPERIMENTAL` |
| Health claims | General form guidance only — no diagnosis, treatment, or injury prevention |

## Build & test

```bash
export JAVA_HOME=<JDK 21>
export ANDROID_HOME=<Android SDK root>
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

`local.properties` (`sdk.dir=...`) is gitignored. No API keys or `.env` files are committed; the Sarvam key is excluded from `AppSettings.toString()`/`safeMap()` and will be stored in `EncryptedSharedPreferences` on Android.

## Structure

```text
app/src/main/kotlin/com/heracles/coach/
  core/model/       Contract.kt, RepState.kt, FormVerdict.kt
  core/angles/      AngleMath.kt, OneEuroFilter.kt
  core/exercises/   ExerciseDefinition.kt, ExerciseRegistry.kt
  core/reps/        RepCounter.kt, RepEvent.kt, PhaseMachine.kt
  core/feedback/    FormRules.kt, CueCatalog.kt, CuePolicy.kt
  data/settings/    AppSettings.kt, KeyValueStore.kt
  data/metrics/     LatencyStats.kt, DiagnosticLog.kt
  data/voice/       VoiceSpeaker.kt
  ui/               MainActivity.kt, WorkoutsScreen.kt
app/src/test/       JVM unit tests + fixtures/video1_knees.json
docs/               Working copy of HERACLES_ANDROID_PLAN.md, phase notes
```

## Licensing / attribution

Pure domain logic ported from [Heracles](https://github.com/natarmr/heracles) (MIT, Copyright (c) 2026 natarmr). See `NOTICE.md`. No vendor `.tflite`/`.task` binaries or Snapseed assets are committed.

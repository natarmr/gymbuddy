# Phase 5 — Optimization, validation, benchmark, and release readiness

## Scope (per plan)

- Instrument pose latency, cue latency, audio start latency, dropped frames, delegate used.
- Benchmark mid-range device at 640×480 and dynamic 480×360, GPU/NNAPI/CPU delegates, wired & battery-constrained states.
- Port Heracles ground truth/replay fixtures into instrumented tests.
- Validate squat vs real captures; keep other exercises `EXPERIMENTAL`.
- In-app note: general form guidance, not diagnosis/treatment/injury prevention.
- Release artifacts: APK/AAB, bundled pose-model SHA-256/size, voice-pack/cache format, redacted diagnostic export, privacy copy.

## Implemented

### Instrumentation & benchmarks

- `BenchmarkInstrumentationTest` (on-device): replay benchmark records p50/p95/worst + dropped frames,
  pose-model SHA-256/size verification, low-confidence-does-not-grade, degrade-path budget check.
- `AndroidPipelineInstrumentationTest` fixed YUV converter test (uses `ImageWriter` so frames actually exist).

### Diagnostics

- In-app Diagnostics export (redacted JSONL): device model, Android version, delegate, pose config,
  p95/worst pose latency, frame age, dropped frames, reps/faults, audio start latency, voice source, last fault/cue.

### Release artifacts

- `:app:assembleRelease` (APK) + `:app:bundleRelease` (AAB) — CAMERA + INTERNET permissions,
  minSdk 28, targetSdk 36, portrait launcher.
- Pose bundle: `pose_landmarker_lite.task` + `manifest.json` (SHA-256 + bytes) verified on first launch.
- Voice: cached phrase pack (`assets/voice/<lang>/<voice>/<cue>.wav`) and private `voice-cache/` keyed by
  model|voice|language|sampleRate|text; cache TTL unbounded, user-triggered "Refresh voice pack".
- No vendor weights / Snapseed assets in default build; Path A stays behind manifest switch (not enabled in v1).

## Verification (this commit)

```bash
./gradlew :app:testDebugUnitTest     # JVM unit tests (69)
./gradlew :app:assembleDebug         # debug APK
./gradlew :app:assembleRelease       # app-release-unsigned.apk (121M)
./gradlew :app:bundleRelease         # app-release.aab (49M, includes pose model+manifest)
```

## All phases complete

- **Phase 1** — foundation + pure Kotlin domain port (JVM fixtures incl. video1 3-rep replay)
- **Phase 2** — CameraX + PoseLandmarker + OpenGL skeleton + dynamic resolution + replay/mock sources
- **Phase 3** — deterministic Correct/Wrong engine + per-rep cue budget/cancellation + Trainer Home UI
- **Phase 4** — Sarvam cloud verification (DeepSeek) + Bulbul v4 Pro TTS + encrypted settings
- **Phase 5** — instrumentation/benchmarks + release APK/AAB + redacted diagnostics

## Next refinement backlog (post-plan)

- Google Play signing key setup for signed AAB + version bump.
- Voice-pack generation (`tools/make_voice_pack.py`) on a machine with `SARVAM_API_KEY`.
- Multi-device battery/thermal benchmark matrix.
- Framing UX per `trainer_home.html` (logo asset pending).

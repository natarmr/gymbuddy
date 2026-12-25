# Phase 2 — High-speed camera, pose, and overlay pipeline

## Done

- **CameraXSource**: 720p preview + 640×480 analysis `ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST`, 3-buffer reusable direct RGBA pool, zero-allocation BT.601 `YuvToRgbaConverter`, single-thread inference drain with stale-frame replacement (no queue growth), rolling FPS and dropped-frame counters. Rotation handled once via MediaPipe `ImageProcessingOptions`.
- **Pose runtime**: `MediaPipePoseSource` on MediaPipe Tasks Vision 1.5.0 (`PoseLandmarker` VIDEO mode, `numPoses = 1`), GPU → NPU → CPU delegate ladder, warm-up during setup, single long-lived session, reusable direct ByteBuffer, visibility-weighted confidence. `ModelAssetManager` verifies `assets/pose/manifest.json` SHA-256/bytes and stages the open `pose_landmarker_lite.task` in app-private storage; missing model falls back to mock/replay instead of crashing.
- **Dynamic resolution ladder**: if pose p95 > 33 ms for 30 frames, analysis drops 640×480 → 480×360 by nearest-neighbor sampling in the converter (no CameraX use-case rebind).
- **OpenGL ES overlay**: `SkeletonOverlayView` draws 33 normalized landmarks with cached FloatBuffers (`RENDERMODE_WHEN_DIRTY`, no per-frame allocation), BlazePose connections, highlighted squat joints.
- **Offline/replay**: `PoseSource` boundary + `MockPoseSource`, `ReplayPoseSource` (Heracles `video1_knees.json` → synthetic 33-landmark side-view poses via `SyntheticPoseFactory`), `RecordedPoseSource` (JSONL landmark frames).
- **Pure orchestrator**: `WorkoutEngine` wires PoseFrame → `jointAngles` + `PhaseMachine` (including peak lean during the rep) → `FormRules` → `CuePolicy` → `HudState`/`CueDecision`, plus `LatencyStats`/`DiagnosticLog`. Added `WorkoutEngineReplayTest` (55 JVM tests total pass).
- **Functional UI**: `CameraScreen` + `WorkoutCoordinator` showing preview, GL skeleton, rep count, phase, verdict, cue, confidence, p95 latency, delegate, Recalibrate, Camera/Replay/Mock switch, strictness chips, redacted diagnostics dialog, privacy & general-guidance copy. Visual styling is placeholder pending reference images.
- **Dev tool**: `tools/fetch_pose_model.py` downloads the open Lite model and writes the gitignored manifest (SHA-256 + bytes).

## Verification

```bash
./gradlew :app:testDebugUnitTest   # 55 tests pass
./gradlew :app:assembleDebug       # APK builds with bundled pose model
```

## Next

- Restyle `CameraScreen` to match the provided UI reference images.
- Phase 3/4: voice cue playback (cached Sarvam phrase pack + Android TTS fallback), stale audio cancellation.
- Phase 5: on-device latency/replay validation and release artifacts.

# Heracles Android — Native, Fast, On-Device Form Coach

## Purpose & scope

Build a **native Android** workout form grader from the useful parts of the Heracles Python project, with an optimized runtime inspired by the Snapseed architecture findings.

The product should:

- Use the **camera only**; no video leaves the phone.
- Run **local pose detection** with an open/MediaPipe model.
- Deliver **Correct / Wrong** verdicts locally after each rep.
- Speak a short correction with **Sarvam TTS**, minimally and mostly from cached audio.
- Avoid generative AI in the grading loop entirely.

### Explicit constraints

| Constraint | Decision |
|---|---|
| Platform | Native Android, Kotlin, Jetpack Compose UI + OpenGL pose overlay |
| Pose model | Open / MediaPipe pose model only; **do not reuse Snapseed/TFLite weights for whole-body pose** |
| Optional auxiliary models | Snapseed **Path A** `.tflite` weights may be used only where they solve a real problem and have open glue (face detection, 468-landmark mesh, person matting); they are never core body-pose substitutes |
| v1 model target | BlazePose / PoseLandmarker Lite, landmark/general-pose capable |
| ML decision making | Deterministic geometry + rules only; **no LLM grading** |
| Sarvam role | **Speech synthesis only** |
| Sarvam usage | Static phrase catalogue pre-rendered once; live calls only for cache misses |
| Network in hot loop | None during reps (optional fetch/prefetch before workout) |
| Offline path | Camera, pose, grading, cached voice, and HUD work offline |
| v1 release owner | Squat first; no medical claims, no universal form certification |

**Sarvam assumption:** use **Bulbul TTS** (`bulbul:v4-flash` preferred; `bulbul:v3` same request contract) as the only Sarvam dependency. Sarvam does not grade form in this app.

---

## 1. What to salvage (and what not to)

### Salvage from Heracles (`github.com/natarmr/heracles`)
Heracles is a Windows/Python/MIT project using OpenCV, MediaPipe, pyttsx3, and Kimi via Cerebras. For Android, only the pure/domain parts are worth porting.

| Heracles asset | Android salvage | Decision |
|---|---|---|
| `repcoach/contract.py` | Kotlin data classes and validation rules | Keep shape and semantics: 33 normalized landmarks, visibility, phases, cue states, `LastRep` |
| `repcoach/angles.py` | `AngleMath.kt`, smoothing and angle utilities | Port pure functions and tests |
| `reps.py` | `RepCounter.kt`, state machine, hysteresis, min dwell | Port the transition logic; adapt to MediaPipe input/output |
| `exercises.py` | `ExerciseRegistry.kt`, squat thresholds and strictness levels | Keep squat `VALIDATED`; curl/push-up/press/plank remain experimental |
| `coach.py::local_faults` | `FormRules.kt` | Port forward lean, shallow depth, fast tempo; make all cues local and typed |
| `coach.py::should_cue` | `CuePolicy.kt` | Speak on every faulty rep; on good reps every 3rd rep, with cooldown/cancel |
| `config.py` | `AppSettings.kt` | Keep safety behavior: never print API keys; represent config safely |
| `mock_feed.py`, `tests/data/`, ground-truth fixtures | Android replay/test fixtures | Port synthetic frame streams and rep/angle test vectors |
| `metrics.py`, `site/data/latency.json` | `LatencyStats.kt`, diagnostics UI | Keep worst-case and p95 reporting, not just averages |
| `speak.py` speaker interface | `VoiceSpeaker` interface | Keep boundary: `speak(cue)` and `close()`; replace implementation |
| `runtime.py` bounded workers | coroutines/concurrency design | Keep separation between frame, classification, and audio scheduling |
| `llm.py`, Kimi prompt/guard, Cerebras/OpenAI code | **Delete** | No LLM needed for local grading or Sarvam voice |
| `pyttsx3` desktop playback | Android TTS fallback only | Do not use as the primary voice path |
| `server.py`, HUD, Kimi smoke scripts | Not needed | Replace with native Compose/OpenGL UI |

### Salvage from Snapseed analysis
Snapseed gave us both an architecture lesson and a set of optional auxiliary model weights. Use the architecture lesson everywhere; use the weights only behind an explicit Path A switch:

- **Small on-device model**, not a large generative model.
- **Delegate ladder**: GPU/NPU if available → CPU fallback.
- **Tiny input resolution** and GPU final rendering.
- **Frame gating**: infer only on the latest frame; never queue stale work.
- **Model session caching/warm-up**: keep PoseLandmarker alive and warm it during startup/camera permission.
- **Semantic ML output, pixel work on GPU**: model returns landmarks; OpenGL draws skeleton.
- **Lazy heavy stuff**: Sarvam audio is cached; no remote model download in the workout hot loop.
- **Server-light posture**: unlike Snapseed, the app never needs the inference endpoint.

### Reuse boundaries

**Core grading never uses Snapseed weights.** Whole-body landmarks come from the open/MediaPipe pose model. Snapseed `.tflite` binaries may be used **only** for auxiliary features where their input/output contract and glue are already known, and only if kept out of git:

| Path A model | Where it may help | Open glue/runtime | Status |
|---|---|---|---|
| `facedetector-back.tflite` (0.76 MB) | Face presence/framing or face-alignment hints; not core squat angles | open MediaPipe anchors + NMS | Usable with work |
| `facemesh_lite_468...f16.tflite` (0.60 MB) | Face landmark checks, gaze/face availability | open 468-landmark decoder | Usable with work |
| `mobile_bg_removal_v8_w_metadata.f16.tflite` (16.8 MB) | Person matting for foreground emphasis or confetti/overlay mask | drop-in MediaPipe `ImageSegmenter` task metadata | Best drop-in candidate |
| `face_segmentation_xenoformer...int8.tflite` (15.8 MB) | Face-part labels for future retouch/face UI | No recovered 15-class label map | Do not use without Ghidra or equivalent evidence |
| `magictouch_encoder/decoder` | Interactive masks / object selection | C++ skip + blending glue unresolved | Do not use in v1 |
| `.emd` cascades | Face attribute gates | Proprietary format/loader | Do not use |
| Juno Erase stack | Generative inpainting | No runtime graph glue | Do not use |

Do not reuse Snapseed `.emd`, textures, shaders, fonts, strings, or branding under either path.
- Heracles desktop capture loop and Kimi prompt.
- Any `SARVAM` API key committed to source control.

---

## 2. Target architecture

```text
CameraX (720p preview / 640×480 analysis target)
  └─> ImageAnalysis KEEP_ONLY_LATEST
        └─> reusable rotated RGB buffer
              └─> MediaPipe PoseLandmarker Lite (delegate)
                    └─> landmarks/visibility
                          └─> AngleMath + RepCounter
                                └─> FormRules
                                      └─> Verdict + CueId
                                            └─> VoiceSpeaker → local audio cache
Army A/B pipeline: pose mostly competes; geometry is sub-ms
```

### Runtime components

1. **Camera source**
   - CameraX `CameraProvider`, `ResolutionSelector` targeting 640×480 or 720p.
   - `ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST` with backpressure; if pose inference is busy, drop the frame.
   - Reusable direct buffers; convert YUV→RGB only once, at analysis resolution.
   - Orientation handled once from the analysis metadata, not by allocating a rotated `Bitmap` each frame.

2. **Pose source**
   - `PoseLandmarker` with a BlazePose-style model, `runningMode = LIVE`, `numPoses = 1`.
   - `minPoseDetectionConfidence ≈ 0.5`, `minPosePresenceConfidence ≈ 0.5`, `minTrackingConfidence ≈ 0.5` initially; expose them as settings.
   - **GPU delegate** first when available; **NNAPI/CPU** fallback.
   - Optional ROI crop from the previous person bounding box. Snapseed-style small tensors: keep model input as small as the model accepts while preserving pose stability.
   - Keep the session warm; release only on camera pause or app destroy.
   - Dynamic resolution schedule: 720p → 640×480 → 480×360 if p95 latency or thermals degrade.

3. **Geometry and rep counter**
   - 33 landmarks `(x, y, z optional, visibility)`, normalized coordinates. If z is absent, ignore it for phase switching.
   - Smooth with the Heracles `0.4` EMA factor first; only switch to OneEuro if benchmarks show jitter.
   - Squat state machine: `STANDING → DESCENDING → BOTTOM → ASCENDING → STANDING`, with `HOLD` and `PAUSED`.
   - Hysteresis uses squat `125°` down / `160°` up / `35°` band; min dwell 3 frames.
   - Capture baseline torso lean during the first second of standing at `STANDING`; recalibrate only when user taps “Recalibrate”.
   - Emit `RepCompleted` once per cycle with depth, tempo, hip/knee angles, torso lean, drift, and validity.

4. **Overlay**
   - Custom **OpenGL ES overlay** for the 33-point skeleton; Compose only for controls and text.
   - Draw once per rendered frame, not once per inference; keep line/point buffers cached.
   - Show rep count, phase, verdict, camera confidence, and the same spoken cue as local text.
   - No disk-based animation loop or JSONL queue on the hot path.

5. **Diagnostics**
   - Local metrics: frame age, pose latency p50/p95/worst, dropped frames, reps, faults, delegate used, audio start latency.
   - Export only when the user requests a diagnostic file; never log API keys, audio bodies, or raw video.

---

## 3. Correct / Wrong engine (replaces Kimi)

A deterministic rule engine converts rep features into one cue. Keep the user-facing language to **“Correct”** or **“Wrong”**, plus exactly one short correction.

### Input
Per completed rep:

```kotlin
data class RepFeatures(
  val exercise: String,
  val repIndex: Int,
  val depthDeg: Float,
  val tempoSec: Float,
  val torsoLeanDeg: Float,
  val kneeDriftDeg: Float?,
  val valid: Boolean,
  val confidence: Float
)
```

### Output

```kotlin
sealed interface FormVerdict {
  data object Correct : FormVerdict
  data class Wrong(val cue: CueId) : FormVerdict
  data object LowConfidence : FormVerdict
}
```

### Squat rules for v1
- Wrong if `depth < 45°` (“depth short”).
- Wrong if `torsoLean > max(baseline + 35°, 38°)` for at least 4 frames (“leaning forward”).
- Wrong if `tempo < 0.8s` (“too fast”).
- Correct if valid and depth passes, drift passes (`drift < 8°` as an initial proxy).
- Low-confidence if person is missing or tracking confidence is too low for repeated frames.
- Priority order: camera/confidence → depth → lean → drift → tempo.

### Other exercises
Port Heracles registry entries, but keep them **EXPERIMENTAL**:
- bicep curl: elbow `50°` down / `160°` up, hints: keep torso still, anchor elbow.
- push-up: elbow `90°` down / `160°` up, hints: aligned shoulders/hips/ankles.
- overhead press: elbow `90°` down / `170°` up, hints: upright torso, lockout.
- plank: no rep count, body-line deviation rules.
Do not market any non-squat verdict as validated until locally calibrated.

### Cue policy
- **At most one spoken cue per rep.**
- Faulty reps: speak immediately on completion; do not queue a second correction.
- Good reps: speak every 3rd rep (`repIndex % 3 == 1`) to reduce chatter.
- Cooldown: 1–2 seconds minimum between cues.
- New rep supersedes an unfinished/stale cue; cancel pending audio.
- Wrong verdicts always include one actionable correction, never a score or medical claim.

### Static phrase catalogue
Use short user-language keys, not free-form LLM generation:

| CueId | Spoken template | Why |
|---|---|---|
| `correct` | “Correct. Push through your heels.” | reinforcement |
| `wrong_depth` | “Depth short. Bend your knees lower.” | squat depth |
| `wrong_forward_lean` | “Leaning forward. Keep your chest tall.” | torso angle |
| `wrong_knee_drift` | “Knees inward. Drive them out.” | drift |
| `wrong_tempo` | “Too fast. Slow the descent.” | tempo |
| `wrong_camera` | “Reposition. Use a side view.” | low confidence |
| `no_person` | “No person detected. Face the camera.” | tracking |

Keep the catalogue under 10 words per cue where possible, and let users pick a language.

---

## 4. Sarvam voice: cached, deterministic, minimal-use

### Model contract
Sarvam Bulbul handles **only text-to-speech**. It never reads the user’s video, never grades, and is never called inside the category of “AI coaching”.

Recommended defaults:

```json
{
  "model": "bulbul:v4-flash",
  "language_code": "en-IN",
  "speaker": "<selected voice ID for this model>",
  "pace": 1.0,
  "temperature": 0.6,
  "speech_sample_rate": 22050,
  "output_audio_codec": "wav"
}
```

### Runtime integration

```kotlin
interface VoiceSpeaker {
  fun speak(cue: CueId, language: String, speaker: SpeakerId)
  fun stop()
  fun close()
}
```

1. Map `CueId` → static localized text.
2. Compute a cache key: `model + speaker + language_code + sample_rate + normalized_text`.
3. If a WAV/MP3 exists locally, play it with Media3/ExoPlayer (or `AudioTrack` if needed for tighter control).
4. If only Android TTS is selected, use system TTS immediately.
5. If live Sarvam is selected and no cache exists, make **one** request:
   - `POST https://api.sarvam.ai/text-to-speech`
   - Header: `api-subscription-key: <user key>`
   - Decode base64 `audios[0]` to WAV, write it to `filesDir/voice-cache/…`, then play.
6. Never call Sarvam per rep for an already-cached phrase. Use Sarvam only for phrase-pack generation, language/voice selection, or a one-time user-enabled refresh.
7. Optional offline helper script (not shipped in the app) can pre-generate a phrase pack with the user’s key; the app can also generate and download it as a “voice pack” with progress/cancel.

### Settings
- `SARVAM_MODE = cached | live_fallback | off`
- `SARVAM_MODEL = bulbul:v4-flash | bulbul:v3`
- `SARVAM_VOICE = ...` (model-specific voice IDs)
- `SARVAM_LANGUAGE = en-IN | hi-IN | ...`
- Key stored only in `EncryptedSharedPreferences`; `.env`/build scripts are not committed.
- If missing or quota-exhausted, fall back to cached WAVs, then Android TTS; never block the rep counter.

---

## 5. Performance budget and optimization rules

### Budgets
- The cue must **complete before the next rep starts**. Use Heracles’ worst-case mindset: track p95 and worst-case, not just mean.
- Pose: target **p95 ≤ 33 ms** for the analysis frame; degrade resolution before animation frame rate.
- Angle/state logic: **<1 ms**; runs on the pose corpus without touching the camera or UI.
- Verdict lookup: **<1 ms**.
- Cached audio start: **<50 ms** after rep completion.
- Live Sarvam cache-miss: allowed to take 300–1500 ms; never block scoring or the next rep.

### Speed rules borrowed from Snapseed
- One shared pose session, not one interpreter per frame.
- One tiny model, small input (typically 256×256), GPU-accelerated preprocessing/overlay when possible.
- Downscale camera analysis to 640×480 or lower; render at display resolution.
- Drop stale camera frames instead of queue backlog; keep newest only.
- Warm up pose during permission/setup; keep the GPU shader/buffer set alive.
- Poll frame skipped ratio; if p95 > budget for 30 frames, automatically reduce analysis resolution.
- No remote model fetch, database access, or disk logging inside the rep loop.

### Battery/thermal budget
- Start with `720p` preview + `640×480` analysis.
- If the device heats or the frame queue grows, drop analysis to `480×360`.
- If battery saver is on, allow 15–20 fps pose processing while keeping overlay smooth.

---

## 6. Build plan (5 phases)

### Phase 1 — Android foundation and pure domain port
**Goals:** standalone native skeleton; pure Kotlin domain code with no Android dependencies.

- Create a new Android project (`heracles-android`) and keep it separate from the Snapling web app.
- Set up Kotlin, Compose, CameraX, coroutines, and MediaPipe PoseLandmarker.
- Port Kotlin equivalents of `contract.py`, `angles.py`, `reps.py`, `exercises.py`, and `coach.py::local_faults`.
- Add `AppSettings`, `ExerciseRegistry`, `RepCounter`, `FormRules`, `CuePolicy`.
- Add JVM unit tests using Heracles `test_angles.py`, `test_reps.py`, `test_exercises.py`, `test_alerts.py`, plus mock pose fixtures.
- Include telemetry models and redacted logging.
- Remove all Kimi/Cerebras/OpenAI references and prompts.

**Acceptance criteria**
- `.\gradlew :app:testDebugUnitTest` passes.
- Squat counter reproduces `tests/data/video1_knees.json` expectations.
- Threshold overrides (easy/normal/strict) and unknown-exercise errors are covered.
- No network permission required for tests.

### Phase 2 — High-speed camera, pose, and overlay pipeline
**Goals:** live camera at display resolution, pose at small analysis resolution, low allocation, GPU skeleton.

- Add CameraX source with keep-latest backpressure and lifecycle-aware stop/start.
- Add `PoseLandmarkerService` with BlazePose Lite; warm-up during startup/permission.
- GPU delegate first, NNAPI/CPU fallback; record delegate used and frame age in diagnostics.
- Add reusable direct buffers, person ROI crop, and dynamic resolution ladder.
- Build OpenGL ES skeleton overlay; keep Compose state updates to rep count/phase/verdict only.
- Add mock pose source and replay-fixture mode for offline development.
- Optional Path A auxiliary modules, only behind a manifest switch:
  - `FaceDetectorTflite` for `facedetector-back.tflite` + open anchors/NMS.
  - `FaceMeshTflite` for `facemesh_lite_468...f16.tflite` + open landmark decoder.
  - `PersonMattingTask` for `mobile_bg_removal_v8_w_metadata.f16.tflite` as a drop-in `ImageSegmenter`.
  - Keep these vendor binaries **out of git** in an untracked/R2 asset drop; checksum them by SHA-256; the open alternative remains the default swap path. Path A models must never replace whole-body pose landmarks.

**Acceptance criteria**
- Camera overlay matches 33 normalized landmarks at 30 fps on a mid-tier Android phone (or graceful 15–20 fps).
- Pose p95 ≤33 ms or automatic resolution drops to meet it.
- No dropped-frame queue growth; no per-frame allocation in the hot loop.
- Low-confidence frames show “readjust camera,” not Wrong.

### Phase 3 — Local Correct/Wrong grading engine
**Goals:** replace generative coaching with deterministic local rules.

- Implement `RepFeatures` and `FormVerdict`.
- Port Heracles’ local fault policy:
  - depth fault below the configured threshold
  - forward-lean fault using absolute/baseline thresholds and consecutive-frame support
  - too-fast fault under 0.8 seconds
  - knee drift threshold (initially 8 degrees)
- Preserve cue scheduling: one cue per completed rep; corrective cue on every faulty rep; good-rep encouragement every 3rd rep.
- Add cooldown, cancellation of stale cues, and a strict maximum of 10 words per cue.
- Run the evaluator after rep completion; live phase text may update during the rep, but speech should occur at a natural rep boundary.
- Do not send frame data, rep features, or prompts to Sarvam or any other model.

**Acceptance criteria**
- Known good and bad Heracles fixture frames produce the same verdict/cue families.
- A faulty repetition never produces two spoken corrections.
- A late audio request never interrupts the next rep’s audible cue.
- No network call is made during judgement.

### Phase 4 — Sarvam voice output, cached phrase pack, and fallback
**Goals:** make Sarvam a zero-hot-loop speech renderer.

- Define a static phrase catalogue keyed by `CueId`, expression, language, voice, and playback rate.
- Prefer a pre-generated voice pack:
  - Use the Sarvam TTS API **once** from a local build or setup script.
  - Store WAV/MP3 assets under `app/src/main/assets/voice/<language>/<voice>/<cue_id>.wav`.
  - Ship or download the pack before training; no Sarvam call is needed during a workout.
- If live synthesis is enabled:
  - POST to `https://api.sarvam.ai/text-to-speech`.
  - Use `bulbul:v4-flash` by default; select a speaker ID only from that model’s valid catalogue (`bulbul:v3` uses a different speaker set).
  - Every request goes through `SarvamTtsClient`; decode base64 audio, write to app-private storage, and cache by `model|speaker|language|sampleRate|normalizedText`.
  - Serialize requests; cancel stale calls for later reps; enforce a short timeout and cache result whenever successful.
- `VoiceSpeaker` order:
  1. Cached Sarvam audio from app assets or private cache.
  2. Live Sarvam for a missing phrase, if enabled and connectivity is available.
  3. Android system `TextToSpeech` as the final offline fallback.
  4. Silent HUD cue if no TTS engine exists.
- Store the Sarvam key only in Android `EncryptedSharedPreferences` or a user-supplied local settings file; never commit it or print it in diagnostics.

**Acceptance criteria**
- Full squat Correct/Wrong cue set works in airplane mode after first pack acquisition.
- Cache hit starts within 50 ms of rep completion.
- Cache-miss fallback never blocks pose inference or scoring.
- Audio requests never run on the camera/pose thread.
- Clearing storage can rebuild the voice pack without code changes.

### Phase 5 — Optimization, validation, benchmark, and release readiness
**Goals:** prove mobile speed, maintainable contracts, and safe public claims.

- Instrument pose latency, cue latency, audio start latency, dropped frames, and delegate used.
- Benchmark on at least one mid-range device at:
  - 720p preview / 640×480 analysis;
  - dynamic 480×360 analysis;
  - GPU delegate, NNAPI/CPU fallback;
  - wired and battery-constrained states.
- Port Heracles ground truth and replay fixtures into instrumented tests:
  - angles
  - counter transitions
  - hysteresis and dwell behavior
  - fault alerts
  - cue cooldown and supersession
  - unknown exercise / low-confidence handling
  - Sarvam response parsing, cache writes, retry bounds, and TTS fallback
- Validate squat against several real captures, camera distances, and lighting conditions before calling it stable.
- Keep other exercises marked experimental until their own thresholds are validated.
- Add an in-app note that feedback is for general form guidance, not diagnosis, treatment, or injury prevention.
- Prepare release artifacts:
  - one APK/AAB with correct permissions and min-SDK/device filtering
  - bundled and downloaded pose model(s) with SHA-256/size entries
  - bundled voice pack or Sarvam cache format
  - diagnostic export with secrets redacted
  - user-facing camera-permission and privacy copy stating no video leaves the device

**Acceptance criteria**
- Pose inference p95 ≤33 ms on the target device above, or automatic resolution reduction engages.
- Cached audio starts under 50 ms; stale audio is cancelled.
- Unit and instrumentation tests pass with no network.
- Squat replay matches Heracles’ known result; low-confidence capture does not grade.
- A clean install works; removing cache still works via fallback voice.
- No Snapseed/TFLite/Google weights or assets are included in the default build.
- If Path A is enabled, its vendor `.tflite` binaries are not committed and can be removed/swapped via `manifest.json` without a code change.

---

## 7. Module/file structure target

```text
heracles-android/
  app/
    core/
      model/       HudState.kt, RepState.kt, FormVerdict.kt
      angles/      AngleMath.kt, OneEuroFilter.kt
      exercises/   ExerciseRegistry.kt, ExerciseDefinition.kt
      reps/        RepCounter.kt, PhaseMachine.kt
      feedback/    FormRules.kt, CuePolicy.kt, CueCatalog.kt
    data/
      camera/      CameraXSource.kt
      pose/        PoseLandmarkerService.kt, MockPoseSource.kt, ReplayPoseSource.kt
      settings/    AppSettings.kt, KeyValueStore.kt
      metrics/     LatencyStats.kt, DiagnosticLog.kt
      voice/       VoiceSpeaker.kt, CachedSarvamSpeaker.kt,
                   SarvamTtsClient.kt, WaveCache.kt, AndroidTtsSpeaker.kt
    ui/            MainActivity.kt, WorkoutsScreen.kt, CameraOverlay.kt,
                   SettingsScreen.kt, DiagnosticsScreen.kt
    assets/
      pose/        pose_landmarker_lite.task
      voice/       en-IN/<speaker>/correct.wav ...
      # optional Path A vendor model drop (out of git, referenced by manifest.json):
      # facedetector-back.tflite, facemesh_lite_468...f16.tflite,
      # mobile_bg_removal_v8_w_metadata.f16.tflite
  docs/
    HERACLES_ANDROID_PLAN.md (working copy / migration notes)
  tools/
    make_voice_pack.py  # local, manual Sarvam phrase-pack generator
```

The tools script is development-only: it reads a local `SARVAM_API_KEY`, calls Sarvam for the phrase catalog, and emits local audio assets. It is never part of the production app.

---

## 8. Data formats and storage

- **Pose/model assets:** bundled model filename plus SHA-256 and expected bytes in a small manifest; verified on first load.
- **Voice cache:** app-private WAV/MP3 files keyed by model/voice/language/sample rate/text hash.
- **Session data:** in-memory unless user enables history export.
- **Logs:** local JSONL of rep summaries only; no frames, no full landmarks by default, no API keys.
- **Settings:** `exercise`, `strictness`, target FPS, delegate preference, language, Sarvam voice, cue frequency, resolution preference.
- **Troubleshooting:** diagnostic export should include device model, Android version, delegate, current PoseLandmarker config, p95 pose latency, dropped frames, last fault/cue, and whether cached or live voice was used.

---

## 9. Risks, unknowns, and mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Android/TFLite pose model weak on side body movement | False Wrong verdicts | Squat-only v1, confidence gate, baseline calibration, public mode labels |
| GPU delegate unavailable or driver bug | Slow or unstable inference | GPU → NNAPI → CPU ladder, thermal/resolution degrade, per-device benchmark |
| Camera perspective changes knee/torso angles | Thresholds stop working | Require side-view setup, baseline + delta thresholds, “readjust camera” instead of guessing |
| Sarvam key/quota/network failure | No voice cue | Cached phrase pack and Android TTS fallback; never block scoring |
| Sarvam audio too slow/late | Cue arrives after next rep | Pre-generation and local caching; stale audio cancellation |
| Phrases become stale | Old cues repeat | Text/model/voice cache key, user “Refresh voice pack” action, cue dictionary versioning |
| Legal/licence contamination | Project cannot claim a clean licence for vendor weights or ship them in git | Core pose uses only open/MediaPipe models; optional Snapseed Path A weights stay out of git, are manifest-swappable, and can be removed without a code change; never ship `.emd`, textures, shaders, fonts, strings, or branding |
| Medical over-claim | Unsafe user trust | Correct/Wrong plus one neutral action; no diagnosis, injury-prevention, or certification claims |
| Battery/heat overuse | Variable latency on iPhone/Android clones | Adaptive resolution, delegated inference, dropped-frame policy, diagnostics |

---

## 10. Immediate next step

Start Phase 1 by creating `heracles-android/` and porting the pure Kotlin domain plus the Heracles fixture tests. Phase 2 turns on CameraX and PoseLandmarker; Phase 3 removes any prompt/LLM direction and introduces deterministic verdicts; Phase 4 makes Sarvam an offline phrase renderer; Phase 5 measures and publishes the phone-first build.

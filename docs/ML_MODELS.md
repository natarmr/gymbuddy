# ML models & query map (Ascend)

## Models used

| Model | Role | Where | Endpoint / artifact | Data sent |
|---|---|---|---|---|
| **MediaPipe PoseLandmarker Lite** (`pose_landmarker_lite.task`, 5,777,746 B, SHA-256 in `assets/pose/manifest.json`) | 33 normalized body landmarks + visibility; all angles computed locally (`AngleMath`: knee, hip, elbow, body_line, torso_lean_deg, shoulder/hip/elbow x/y) | On-device, GPU → NPU → CPU delegate ladder | Bundled asset, verified on first launch | Camera RGBA / decoded video frame — **never leaves the phone** |
| **DeepSeek v4.1 Flash 1214** (`deepseekv4.1-flash-1214`, via Sarvam Token Factory) | General post-local form verification across 16 basic workouts: reads **only exercise-relevant signals** (`ExerciseSignals`) and returns structured JSON (`verdict`, `whats_right`, `whats_wrong`, `correction`) | Cloud, **post-local**, async on `voice-cue` executor | `https://api.sarvam.ai/v1/chat/completions` (configurable in Settings); header `api-subscription-key` | Exercise name/status + selected signals only (e.g. push-up: elbow angles, body_line, shoulder/head height; squat: knee/hip/torso lean) + confidence + local verdict. No frames, video, audio, raw landmarks, or keys in body. |
| **Sarvam Bulbul v4 Pro** (`bulbul:v4-pro`) | Text-to-speech only: renders short corrections (≤10 words); voice tags selectable for success vs correction; pace 1.15 default | Cloud on cache miss, cached WAV on hit | `https://api.sarvam.ai/text-to-speech`; header `api-subscription-key` | Static correction text + language + pace + voice tag |
| **Sarvam Saaras v4** (`saaras:v4`, Spotter only) | Speech-to-text for spoken workout setup ("squat 12 reps 3 sets 40 kg"), "GO", and "STOP"; deterministic command parsing, no LLM | Cloud, triggered by mic VAD end-of-speech | `POST https://api.sarvam.ai/speech-to-text` (multipart 16 kHz WAV, `keyterms` for exercise names) | Up to 30 s of speech at a time; never stored |
| **Android `TextToSpeech`** | Offline fallback for Trainer; Spotter's "Go"/numbers/"Set done" at pace 1.15 | On-device | System TTS engine | Short correction / count text |

## Query map (how many calls to each cloud model)

All cloud calls happen **after** local pose + deterministic grading, on a single
serialized `voice-cue` thread with short timeouts (verifier 4 s, TTS 8 s). They
never block camera, pose, or the rep counter.

| Trigger | DeepSeek v4.1 Flash calls | Bulbul v4 Pro calls | Notes |
|---|---|---|---|
| Each camera / pose frame | **0** | **0** | Pure on-device MediaPipe + geometry |
| Each completed rep with a scheduled cue | **≤ 1** | **0** on cache hit, **≤ 1** on cache miss | DeepSeek call is cached by SHA-256(endpoint + model + rep numbers); TTS cached by `model\|voiceTag\|language\|sampleRate\|pace\|text` |
| Good rep cue throttling (every 3rd rep) | 0 when no cue | 0 when no cue | `CuePolicy`: good reps every 3rd, faulty reps always |
| Cue cancelled on new descent | 0 | 0 | Queued-but-unstarted tasks dropped via generation check |
| Spotter: spoken setup / "GO" / "STOP" | **0** | **0** | Deterministic parser (`SpotterCommandParser`), no verifier call |
| Spotter: each completed utterance | **0** | **0** | 1 Saaras v4 STT call per captured utterance; TTS counts via on-device Android TTS |
| Warm voice pack (`tools/make_voice_pack.py`) | unchanged | **0** for catalogued phrases | Pre-rendered WAVs in `assets/voice/<lang>/<voice>/<cue>.wav` |
| Video upload analysis | **≤ 1 per cued rep** | same as above | Decoded locally at 10 fps; no upload |

**Upper bound for a 10-rep workout (cold cache):** ≤ 10 verifier queries and
≤ 10 TTS queries (usually fewer because good reps only cue every 3rd rep and
corrections repeat). With a warm voice pack: **0 TTS queries**.

Actual cumulative query counts (`verifier_queries`, `tts_queries`,
`pose_frames`) are included in **Diagnostics → Export diagnostics (redacted)**.

## Generalizing across exercises

- `ExerciseRegistry` defines 5 basic workouts with their own `trackedAngle`
  and hysteresis thresholds: squat (knee 125/160, VALIDATED), bicep-curl
  (elbow 50/160), push-up (elbow 90/160), overhead-press (elbow 90/170),
  plank (body_line, no rep count) — the latter four are `EXPERIMENTAL` locally.
- `PhaseMachine` drives rep count from `definition.trackedAngle`, so curl /
  push-up / press count on elbow flexion rather than knee angle.
- `VerificationRequest` sends **only exercise-relevant signals** via
  `ExerciseSignals.signalsOnly()` plus `trackedAngle`, `exercise`,
  `exerciseStatus`, `confidence`, and `localVerdict`. Push-up gets elbow angles,
  body-line, shoulder/head height; squat gets knee/hip/torso lean — no generic
  angle dump. The system prompt instructs the model to apply exercise-appropriate
  norms instead of squat thresholds.
- Bulbul v4 Pro voice tags for success (`successVoiceTag`) and correction
  (`correctionVoiceTag`) and `speechPace` are configurable in Settings; defaults
  use the model's default voice at pace 1.15 until the tag document is applied.

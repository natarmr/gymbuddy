# Phase 3 — Local Correct/Wrong grading engine and cue discipline

## Done

- `CueScheduler` enforces one cue per completed rep, cooldown (1.5 s), good-rep encouragement every 3rd rep, and generation-based cancellation: starting a new descent increments the generation and invalidates any late audio from the previous rep. Camera/low-confidence cues use cooldown only and never count as Wrong.
- `WorkoutEngine` emits `WorkoutTick.cueRequest` and `cancelPendingCue`, with peak torso lean over the rep (not the standing frame at completion) feeding `FormRules`.
- Android voice path off the camera/pose thread (`voiceExecutor`): `CachedVoiceSpeaker` (cached Sarvam WAV assets/private cache → `AndroidTtsSpeaker` → silent HUD), with `onCancelCue` stopping in-flight playback at rep boundaries and audio start latency recorded in diagnostics.
- Phase 3 JVM acceptance tests: `video1_knees.json` replay grades 3 completed reps as `Correct` with `[CORRECT, NO_PERSON]` cues (no false Wrong on missing detections); two consecutive faulty reps produce exactly one `WRONG_FORWARD_LEAN` cue each and cancel stale audio.
- Instrumentation test suite (`app/src/androidTest`): model SHA-256/size integrity on device, YUV→RGBA conversion pixel check, on-device replay grading, and `MainActivity` launch/HUD visibility with CAMERA permission granted.

## UI reference (trainer_home.html)

Implemented `ui/Theme.kt`, `ui/TrainerHomeScreen.kt`, `ui/CameraScreen.kt`,
`ui/ProgressScreen.kt` to match `trainer_home.html`: ApexForm palette,
Mulish/Instrument Sans OFL fonts, blank 40×48 dp logo slot, `Today` + date
header, two 210 dp dashed-border cards, status banner, and Trainer/Progress
bottom nav. `Upload video` keeps the reference look but launches local bundle
replay (v1 is camera-only, no video leaves the phone). See `docs/UI_REFERENCE.md`.

## Testing status

- JVM unit tests: 61 passing (`:app:testDebugUnitTest`).
- Instrumentation APK builds (`:app:assembleDebugAndroidTest`).
- On-device/emulator execution: Android emulator API 36.1 (KVM) being provisioned to run instrumentation tests and launch the APK; no physical handset attached to this machine.

## Next

- Phase 4: Sarvam Bulbul TTS client (live cache-miss synthesis, serialized requests, short timeout, cache writes) and `tools/make_voice_pack.py`.
- Phase 5: on-device latency benchmarks and release artifacts.

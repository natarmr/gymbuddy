# Phase 4 — Sarvam voice output, cloud verification, cached phrase pack, and fallback

## Flow (post-local, async)

```text
PoseFrame -> angles/state machine -> deterministic local RepFeatures + local verdict
  -> optional cloud verifier (numbers only, structured JSON) -> correction text
  -> Sarvam Bulbul v4 TTS (cached WAV first, live synthesis on miss) -> Android TTS fallback -> silent HUD
```

Local grading stays deterministic and offline-capable: the cloud verifier only
receives rep numbers (never frames, video, audio, or keys), and its correction is
treated as one short spoken cue subject to the per-rep cue budget, cooldown, and
generation cancellation. Failed/timed-out cloud or TTS calls fall back to the
local verdict + cached/Android TTS without blocking pose inference.

## Done

- `SarvamCloudVerifier`: user-configured endpoint/model/header, short timeout, secret in header only, response cache (identical rep numbers hash to one call).
- `StructuredVerdictParser`: tolerant JSON/fenced-JSON parsing, correction word-cap clipping.
- `SarvamTtsClient`: Bulbul v4 (`bulbul:v4-flash` default) deterministic TTS, base64 WAV decode, atomic cache-file writes, zero network on cache hit.
- `tools/make_voice_pack.py`: dev-only phrase-pack generator (SARVAM_API_KEY from env, assets output, all gitignored).
- `WorkoutCoordinator`: off-thread voice executor, generation-checked cloud->TTS, stale-audio cancellation on new descent, redacted diagnostics including cloud verdict.
- Tests: structured-parser fuzz, fake-HTTP verifier/TTS client (no `HttpServer` dependency), cache-hit/no-body-key assertions.

## Verification

```bash
./gradlew :app:testDebugUnitTest   # 69 pass (incl. parser/verifier/TTS)
./gradlew :app:assembleDebug
./gradlew :app:assembleDebugAndroidTest
```

## Next

- Phase 5: on-device latency benchmarks, instrumentation runs, release artifacts.

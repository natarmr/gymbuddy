#!/usr/bin/env python3
"""Development-only Sarvam Bulbul v4 phrase-pack generator.

Reads SARVAM_API_KEY from the local environment and pre-renders the static cue
catalogue into WAV assets so workouts make zero network calls. Never committed
with a key or generated audio; call it once before a workout/training session.
"""

from __future__ import annotations

import base64
import json
import os
import sys
import urllib.request
from pathlib import Path

ENDPOINT = "https://api.sarvam.ai/text-to-speech"
ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app" / "src" / "main" / "assets" / "voice"

PHRASES = {
    "en-IN": {
        "correct": "Correct. Push through your heels.",
        "wrong_depth": "Depth short. Bend your knees lower.",
        "wrong_forward_lean": "Leaning forward. Keep your chest tall.",
        "wrong_knee_drift": "Knees inward. Drive them out.",
        "wrong_tempo": "Too fast. Slow the descent.",
        "wrong_camera": "Reposition. Use a side view.",
        "no_person": "No person detected. Face the camera.",
    },
}


def synthesize(text: str, key: str, language: str, model: str) -> bytes:
    payload = json.dumps({
        "text": text,
        "model": model,
        "language_code": language,
        "speech_sample_rate": 22050,
        "output_audio_codec": "wav",
    }).encode("utf-8")
    req = urllib.request.Request(
        ENDPOINT,
        data=payload,
        headers={
            "Content-Type": "application/json",
            "api-subscription-key": key,
        },
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=30) as response:
        body = json.loads(response.read().decode("utf-8"))
    return base64.b64decode(body["audios"][0])


def main() -> int:
    key = os.environ.get("SARVAM_API_KEY", "")
    if not key:
        print("Set SARVAM_API_KEY in your environment first.", file=sys.stderr)
        return 1
    language = os.environ.get("SARVAM_LANGUAGE", "en-IN")
    voice = os.environ.get("SARVAM_VOICE", "default")
    model = os.environ.get("SARVAM_MODEL", "bulbul:v4-flash")
    phrases = PHRASES.get(language)
    if not phrases:
        print(f"No local phrase catalogue for {language}", file=sys.stderr)
        return 1
    target_dir = OUT / language / voice
    target_dir.mkdir(parents=True, exist_ok=True)
    for cue_id, text in phrases.items():
        wav = synthesize(text, key, language, model)
        (target_dir / f"{cue_id}.wav").write_bytes(wav)
        print(f"Wrote {target_dir / f'{cue_id}.wav'} ({len(wav)} bytes)")
    return 0


if __name__ == "__main__":
    sys.exit(main())

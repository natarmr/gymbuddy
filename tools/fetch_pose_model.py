#!/usr/bin/env python3
"""Development-only helper: fetch the open MediaPipe PoseLandmarker Lite model.

Writes app/src/main/assets/pose/pose_landmarker_lite.task and manifest.json
(SHA-256 + bytes). Both are gitignored; no model weights are committed.
Never called from the app or inside the workout hot loop.
"""

from __future__ import annotations

import hashlib
import json
import shutil
import sys
import urllib.request
from pathlib import Path

MODEL_URL = (
    "https://storage.googleapis.com/mediapipe-models/pose_landmarker/"
    "pose_landmarker_lite/float16/1/pose_landmarker_lite.task"
)
ROOT = Path(__file__).resolve().parents[1]
ASSET_DIR = ROOT / "app" / "src" / "main" / "assets" / "pose"
FILENAME = "pose_landmarker_lite.task"


def main() -> int:
    ASSET_DIR.mkdir(parents=True, exist_ok=True)
    target = ASSET_DIR / FILENAME
    print(f"Downloading {MODEL_URL}")
    with urllib.request.urlopen(MODEL_URL, timeout=120) as response, target.open("wb") as out:
        shutil.copyfileobj(response, out)
    digest = hashlib.sha256(target.read_bytes()).hexdigest()
    size = target.stat().st_size
    manifest = {"filename": FILENAME, "sha256": digest, "bytes": size, "source": MODEL_URL}
    (ASSET_DIR / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n")
    print(f"Saved {target} ({size} bytes, sha256={digest})")
    return 0


if __name__ == "__main__":
    sys.exit(main())

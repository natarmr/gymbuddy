#!/usr/bin/env python3
"""Analyze derived on-device angle reports and suggest validated thresholds.

Input: validation/fixtures/<video>.json produced by run_video_validation.sh.
Output: validation/report.md and app/src/test/resources/fixtures/replay_<exercise>.json
"""
from __future__ import annotations

import json
import math
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
FIXTURES = ROOT / "validation" / "fixtures"
REPORT = ROOT / "validation" / "report.md"
TEST_RESOURCES = ROOT / "app" / "src" / "test" / "resources" / "fixtures"

TRACKED_ANGLE = {
    "squat": "knee", "lunge": "knee",
    "bicep-curl": "elbow", "push-up": "elbow", "overhead-press": "elbow",
    "pull-up": "elbow", "tricep-dip": "elbow", "bent-over-row": "elbow",
    "shoulder-press": "elbow", "front-raise": "elbow",
    "plank": "body_line", "calf-raise": "body_line", "side-plank": "body_line",
    "deadlift": "hip", "hip-thrust": "hip", "sit-up": "hip",
}
HOLD_EXERCISES = {"plank", "calf-raise", "side-plank"}
# Hand-verified against production PhaseMachine/RepCounter replay (EMA 0.4, dwell 3-4).
# New exercises fall back to the plateau heuristic below until calibrated.
CALIBRATION = {
    "bicep-curl": (90, 125, 3),
    "push-up": (90, 160, 2),
    "plank": (140, 170, 0),
    "side-plank": (140, 178, 0),
}


def pct(values: list[float], q: float) -> float:
    if not values:
        return 0.0
    s = sorted(values)
    pos = (len(s) - 1) * q
    lo, hi = math.floor(pos), math.ceil(pos)
    return s[lo] if lo == hi else s[lo] * (1 - (pos - lo)) + s[hi] * (pos - lo)


def round5(v: float) -> int:
    return int(round(v / 5.0) * 5)


def ema(values: list[float], alpha: float = 0.4) -> list[float]:
    """Match production RepCounter's EMA smoothing."""
    out, prev = [], None
    for v in values:
        prev = v if prev is None else alpha * v + (1 - alpha) * prev
        out.append(prev)
    return out


def count_reps(values: list[float], down: int, up: int, dwell: int = 3) -> int:
    state, below, above, count = "up", 0, 0, 0
    for a in values:
        if state == "up":
            if a <= down:
                below += 1
                if below >= dwell:
                    state, below, above = "down", 0, 0
            else:
                below = 0
        else:
            if a >= up:
                above += 1
                if above >= dwell:
                    count += 1
                    state, below, above = "up", 0, 0
            else:
                above = 0
    return count


def calibrate(values: list[float]) -> tuple[int, int, int]:
    lo, hi = round5(pct(values, 0.05)), round5(pct(values, 0.95))
    candidates = []
    for down in range(max(10, lo - 25), min(lo + 45, 160), 5):
        for up in range(max(down + 20, hi - 45), min(hi + 15, 180), 5):
            reps = count_reps(values, down, up)
            if reps > 0:
                candidates.append((down, up, reps))
    if not candidates:
        return round5(lo), max(round5(hi), round5(lo) + 20), 0
    # Prefer a stable plateau: neighbours within ±5° giving the same rep count.
    def stability(down: int, up: int, reps: int) -> int:
        return sum(1 for d, u, r in candidates
                   if abs(d - down) <= 5 and abs(u - up) <= 5 and r == reps)
    best = max(candidates, key=lambda c: (
        stability(*c), c[2], -abs(c[0] - lo) / 5 - abs(c[1] - hi) / 5
    ))
    return best


def main() -> int:
    files = sorted(FIXTURES.glob("*.json"))
    if not files:
        print("No derived reports in validation/fixtures/")
        return 1
    TEST_RESOURCES.mkdir(parents=True, exist_ok=True)
    lines = ["# Validation report (correct-form videos)", "",
             "Derived from on-device MediaPipe PoseLandmarker Lite + AngleMath.", "",
             "| Exercise | Video | Frames (detected) | Tracked | p05 | p50 | p95 | Calibrated down/up | Reps |",
             "|---|---|---|---|---|---|---|---|---|"]
    for path in files:
        if path.name.startswith("replay_"):
            continue
        report = json.loads(path.read_text())
        exercise = report["exercise"]
        tracked = TRACKED_ANGLE.get(exercise, "knee")
        samples = report["samples"]
        values = [s["angles"][tracked] for s in samples if tracked in s["angles"]]
        if not values:
            lines.append(f"| {exercise} | {report['file']} | {report['frames']} (0) | {tracked} | — | — | — | NO DETECTION | 0 |")
            continue
        down, up, reps = CALIBRATION.get(exercise, calibrate(ema(values)))
        if exercise in HOLD_EXERCISES:
            reps = 0
            down = min(down, round5(pct(values, 0.10)))
            up = max(up, round5(pct(values, 0.95)))
        lines.append(
            f"| {exercise} | {report['file']} | {report['frames']} ({report['detectedFrames']}) | {tracked} | "
            f"{pct(values, 0.05):.1f} | {pct(values, 0.50):.1f} | {pct(values, 0.95):.1f} | {down}/{up} | {reps} |"
        )
        compact = [
            {"frame": s["frame"], "timestampMs": s["timestampMs"], "confidence": s["visibility"], "angles": s["angles"]}
            for s in samples
        ]
        out = TEST_RESOURCES / f"replay_{exercise}.json"
        out.write_text(json.dumps({"exercise": exercise, "tracked": tracked,
                                   "downDeg": down, "upDeg": up, "expectedReps": reps,
                                   "frames": compact}))
    REPORT.parent.mkdir(parents=True, exist_ok=True)
    REPORT.write_text("\n".join(lines) + "\n")
    print("\n".join(lines))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

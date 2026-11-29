#!/usr/bin/env python3
"""Prepare the user-selected Pixabay audio. Requires ffmpeg, no Python dependencies.

python tools/prepare_audio.py --source-dir /path/to/downloaded/mp3s
Original downloads are never changed. BGM is copied; SFX get tail trimming and safe peaks.
"""
import argparse
from array import array
import json
import math
from pathlib import Path
import re
import shutil
import subprocess

ASSETS = {
    "sfx_tap": "vadim_makes_sound-soft-app-button-tap-sound-2-547872.mp3",
    "sfx_select": "freesoundeffects-button-click-289742.mp3",
    "sfx_pop": "mikeaveloo-soft_pop-538611.mp3",
    "sfx_complete": "xmer-soft-treble-fast-collect-fade-out-ending-sound-effect-416828.mp3",
    "sfx_success": "universfield-level-complete-143022.mp3",
    "sfx_celebrate": "freesound_community-success-fanfare-trumpets-6185.mp3",
    "sfx_failure": "universfield-playful-failure-310480.mp3",
    "sfx_denied": "vadim_makes_sound-ui-error-denied-sound-2-547856.mp3",
    "sfx_notice": "floraphonic-bloop-3-186532.mp3",
    "sfx_day_end": "floraphonic-marimba-bloop-3-188151.mp3",
    "bgm_main": "33370286-cartoon-relaxing-music-276248.mp3",
}


def prepare(source, destination):
    destination.mkdir(parents=True, exist_ok=True)
    found = {}
    for path in sorted(source.glob("*.mp3")):
        name = re.sub(r"\s*\(\d+\)(?=\.mp3$)", "", path.name)
        if name not in found or path.name == name:
            found[name] = path
    missing = [name for name in ASSETS.values() if name not in found]
    if missing:
        raise SystemExit("Missing files: " + ", ".join(missing))
    for resource, name in ASSETS.items():
        original = found[name]
        output = destination / (resource + ".mp3")
        if resource == "bgm_main":
            shutil.copyfile(original, output)
            print(resource + ": copied unchanged")
            continue
        raw = subprocess.run([
            "ffmpeg", "-v", "error", "-i", str(original), "-ac", "1", "-ar", "44100",
            "-f", "f32le", "pipe:1"
        ], check=True, capture_output=True).stdout
        samples = array("f")
        samples.frombytes(raw)
        peak = max(abs(x) for x in samples)
        window = 441
        audible = [i for i in range(0, len(samples), window)
                   if math.sqrt(sum(float(x) ** 2 for x in samples[i:i+window]) /
                                len(samples[i:i+window])) >= 10 ** (-55 / 20)]
        if not audible or peak == 0:
            raise SystemExit("Silent audio: " + name)
        start = max(0, audible[0] / 44100 - 0.01)
        end = min(len(samples) / 44100, (audible[-1] + window) / 44100 + 0.12)
        gain = 10 ** (-4 / 20) / peak
        filters = (f"atrim=start={start}:end={end},asetpts=PTS-STARTPTS,volume={gain},"
                   f"afade=t=out:st={max(0, end-start-0.015)}:d=0.015")
        subprocess.run([
            "ffmpeg", "-v", "error", "-y", "-i", str(original), "-af", filters,
            "-ac", "1", "-ar", "44100", "-codec:a", "libmp3lame", "-q:a", "3",
            "-map_metadata", "-1", str(output)
        ], check=True)
        print(json.dumps({"resource": resource, "seconds": round(end-start, 3)}, ensure_ascii=False))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source-dir", type=Path, required=True)
    parser.add_argument("--output-dir", type=Path,
                        default=Path(__file__).resolve().parents[1] / "app/src/main/res/raw")
    args = parser.parse_args()
    prepare(args.source_dir, args.output_dir)

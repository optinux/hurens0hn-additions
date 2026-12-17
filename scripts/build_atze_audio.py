#!/usr/bin/env python3
"""
Build mono OGG Vorbis voice-line assets and sounds.json for Atze Schröder.

Reads up to 3 user-provided clips from assets-src/atze/audio/ (.mp3, .wav, .ogg, .flac, .m4a, .aac),
trims leading/trailing silence, normalizes loudness (EBU R128), converts to mono 32kHz OGG Vorbis
for 3D positional playback, and writes sounds/atze/voice_{1,2,3}.ogg + sounds.json.

If assets-src/atze/audio/ has fewer than 3 clips, distinct neutral placeholder chimes are
synthesized for the missing slots so the resource pack and build always work out of the box.
"""

from __future__ import annotations

import json
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOD_ID = "hurens0hn-additions"
SRC_AUDIO_DIR = ROOT / "assets-src" / "atze" / "audio"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / MOD_ID
OUT_SOUNDS_DIR = ASSETS / "sounds" / "atze"
SOUNDS_JSON = ASSETS / "sounds.json"

SUPPORTED_EXTS = {".mp3", ".wav", ".ogg", ".flac", ".m4a", ".aac", ".opus"}

PLACEHOLDER_FILTER_GRAPHS = [
    # Slot 1: Warm two-note rising chime (C5 -> E5)
    "sine=frequency=523.25:duration=0.25[a];"
    "sine=frequency=659.25:duration=0.35[b];"
    "[a][b]concat=n=2:v=0:a=1,"
    "afade=t=in:st=0:d=0.02,afade=t=out:st=0.45:d=0.14,"
    "loudnorm=I=-18:TP=-2.0:LRA=9",
    # Slot 2: Three-note ascending arpeggio (C5 -> E5 -> G5)
    "sine=frequency=523.25:duration=0.18[a];"
    "sine=frequency=659.25:duration=0.18[b];"
    "sine=frequency=783.99:duration=0.32[c];"
    "[a][b][c]concat=n=3:v=0:a=1,"
    "afade=t=in:st=0:d=0.02,afade=t=out:st=0.52:d=0.15,"
    "loudnorm=I=-18:TP=-2.0:LRA=9",
    # Slot 3: Playful two-note descending chime (G5 -> D5)
    "sine=frequency=783.99:duration=0.22[a];"
    "sine=frequency=587.33:duration=0.35[b];"
    "[a][b]concat=n=2:v=0:a=1,"
    "afade=t=in:st=0:d=0.02,afade=t=out:st=0.42:d=0.14,"
    "loudnorm=I=-18:TP=-2.0:LRA=9",
]


def ensure_readme() -> None:
    SRC_AUDIO_DIR.mkdir(parents=True, exist_ok=True)
    readme = SRC_AUDIO_DIR / "README.txt"
    if not readme.exists():
        readme.write_text(
            "Atze Schroeder Audio Source Folder\n"
            "==================================\n"
            "Drop up to 3 audio clips here (.mp3, .wav, .ogg, .flac, .m4a, .aac) and run:\n"
            "  python3 scripts/build_atze_audio.py\n\n"
            "The script trims silence, normalizes loudness, converts each clip to mono OGG Vorbis\n"
            "(required by Minecraft for 3D positional audio attenuation), and updates sounds.json.\n"
            "Any missing slots (fewer than 3 clips) use synthesized neutral placeholder chimes.\n",
            encoding="utf-8",
        )


def find_source_clips() -> list[Path]:
    if not SRC_AUDIO_DIR.exists():
        return []
    clips = [
        p for p in sorted(SRC_AUDIO_DIR.iterdir())
        if p.is_file() and p.suffix.lower() in SUPPORTED_EXTS and not p.name.startswith(".")
    ]
    return clips[:3]


def run_ffmpeg(cmd: list[str]) -> None:
    result = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    if result.returncode != 0:
        raise RuntimeError(f"ffmpeg failed ({' '.join(cmd)}):\n{result.stderr}")


def convert_user_clip(src: Path, dst: Path) -> None:
    filter_chain = (
        "silenceremove=start_periods=1:start_duration=0.02:start_threshold=-45dB,"
        "areverse,"
        "silenceremove=start_periods=1:start_duration=0.02:start_threshold=-45dB,"
        "areverse,"
        "loudnorm=I=-16:TP=-1.5:LRA=11"
    )
    run_ffmpeg([
        "ffmpeg", "-y", "-hide_banner", "-loglevel", "error",
        "-i", str(src),
        "-vn", "-ac", "1", "-ar", "32000",
        "-af", filter_chain,
        "-c:a", "libvorbis", "-q:a", "2",
        str(dst),
    ])


def generate_placeholder_clip(slot_idx: int, dst: Path) -> None:
    run_ffmpeg([
        "ffmpeg", "-y", "-hide_banner", "-loglevel", "error",
        "-f", "lavfi", "-i", "anullsrc=channel_layout=mono:sample_rate=32000",
        "-filter_complex", PLACEHOLDER_FILTER_GRAPHS[slot_idx],
        "-ac", "1", "-ar", "32000",
        "-c:a", "libvorbis", "-q:a", "2",
        str(dst),
    ])


def write_sounds_json() -> None:
    data = {}
    for i in range(1, 4):
        data[f"entity.atze.voice_{i}"] = {
            "subtitle": f"subtitles.{MOD_ID}.entity.atze.voice",
            "sounds": [
                {
                    "name": f"{MOD_ID}:atze/voice_{i}",
                    "attenuation_distance": 24,
                }
            ],
        }
    SOUNDS_JSON.parent.mkdir(parents=True, exist_ok=True)
    SOUNDS_JSON.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def main() -> int:
    ensure_readme()
    OUT_SOUNDS_DIR.mkdir(parents=True, exist_ok=True)
    user_clips = find_source_clips()

    for idx in range(3):
        out_path = OUT_SOUNDS_DIR / f"voice_{idx + 1}.ogg"
        if idx < len(user_clips):
            print(f"Converting user clip {user_clips[idx].name} -> {out_path.name}")
            convert_user_clip(user_clips[idx], out_path)
        else:
            print(f"Generating neutral placeholder tone -> {out_path.name}")
            generate_placeholder_clip(idx, out_path)

    write_sounds_json()
    print(f"Wrote {SOUNDS_JSON} and 3 mono OGG Vorbis clips in {OUT_SOUNDS_DIR}")
    return 0


if __name__ == "__main__":
    sys.exit(main())

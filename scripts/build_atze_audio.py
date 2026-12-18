#!/usr/bin/env python3
"""
Build mono OGG Vorbis voice-line assets and sounds.json entries for Atze Schröder.
Uses scripts/audio_pipeline.py so Atze and Marcell sounds merge cleanly into sounds.json.
"""

from __future__ import annotations

import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))

from audio_pipeline import SUPPORTED_EXTS, convert_to_mono_ogg, merge_sounds_json, synthesize_mono_ogg

MOD_ID = "hurens0hn-additions"
SRC_AUDIO_DIR = ROOT / "assets-src" / "atze" / "audio"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / MOD_ID
OUT_SOUNDS_DIR = ASSETS / "sounds" / "atze"
SOUNDS_JSON = ASSETS / "sounds.json"

PLACEHOLDER_FILTER_GRAPHS = [
    "sine=frequency=523.25:duration=0.25[a];"
    "sine=frequency=659.25:duration=0.35[b];"
    "[a][b]concat=n=2:v=0:a=1,"
    "afade=t=in:st=0:d=0.02,afade=t=out:st=0.45:d=0.14,"
    "loudnorm=I=-18:TP=-2.0:LRA=9",
    "sine=frequency=523.25:duration=0.18[a];"
    "sine=frequency=659.25:duration=0.18[b];"
    "sine=frequency=783.99:duration=0.32[c];"
    "[a][b][c]concat=n=3:v=0:a=1,"
    "afade=t=in:st=0:d=0.02,afade=t=out:st=0.52:d=0.15,"
    "loudnorm=I=-18:TP=-2.0:LRA=9",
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


def main() -> int:
    ensure_readme()
    OUT_SOUNDS_DIR.mkdir(parents=True, exist_ok=True)
    use_placeholders_only = "--placeholders" in sys.argv[1:]
    user_clips = [] if use_placeholders_only else find_source_clips()
    sound_entries: dict[str, object] = {}

    for idx in range(3):
        out_path = OUT_SOUNDS_DIR / f"voice_{idx + 1}.ogg"
        if idx < len(user_clips):
            print(f"Converting user clip {user_clips[idx].name} -> {out_path.name}")
            convert_to_mono_ogg(user_clips[idx], out_path)
        else:
            print(f"Generating neutral placeholder tone -> {out_path.name}")
            synthesize_mono_ogg(PLACEHOLDER_FILTER_GRAPHS[idx], out_path)

        sound_entries[f"entity.atze.voice_{idx + 1}"] = {
            "subtitle": f"subtitles.{MOD_ID}.entity.atze.voice",
            "sounds": [
                {
                    "name": f"{MOD_ID}:atze/voice_{idx + 1}",
                    "attenuation_distance": 24,
                }
            ],
        }

    merge_sounds_json(SOUNDS_JSON, sound_entries)
    print(f"Merged Atze sound entries into {SOUNDS_JSON}")
    return 0


if __name__ == "__main__":
    sys.exit(main())

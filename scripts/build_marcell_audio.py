#!/usr/bin/env python3
"""
Build mono OGG Vorbis audio clips, sounds.json entries, and exact duration manifest
for Marcell D'Avis (dial, knock, hello, anruf, kunden).

Source clips live in assets-src/marcell/audio/:
  dial.mp3, knock.mp3, hello.mp3 (or hallo.mp3), anruf.mp3, kunden.mp3
Missing clips fall back cleanly to distinct synthesized placeholder tones so builds never fail.
"""

from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))

from audio_pipeline import (
    SUPPORTED_EXTS,
    convert_to_mono_ogg,
    merge_sounds_json,
    probe_duration_ms,
    synthesize_mono_ogg,
)

MOD_ID = "hurens0hn-additions"
SRC_AUDIO_DIR = ROOT / "assets-src" / "marcell" / "audio"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / MOD_ID
OUT_SOUNDS_DIR = ASSETS / "sounds" / "marcell"
SOUNDS_JSON = ASSETS / "sounds.json"
MANIFEST_JSON = ASSETS / "marcell_audio_manifest.json"

CLIPS = [
    ("dial", ["dial"], "subtitles.hurens0hn-additions.marcell.dial", 20),
    ("knock", ["knock"], "subtitles.hurens0hn-additions.marcell.knock", 24),
    ("hello", ["hello", "hallo"], "subtitles.hurens0hn-additions.marcell.hello", 24),
    ("anruf", ["anruf"], "subtitles.hurens0hn-additions.marcell.anruf", 24),
    ("kunden", ["kunden"], "subtitles.hurens0hn-additions.marcell.kunden", 28),
]

PLACEHOLDER_FILTERS = {
    # dial: classic 440+350Hz dual dial tone beep
    "dial": (
        "sine=frequency=440:duration=0.35[a];"
        "sine=frequency=350:duration=0.35[b];"
        "[a][b]amix=inputs=2:duration=shortest,"
        "afade=t=in:st=0:d=0.02,afade=t=out:st=0.25:d=0.10,"
        "loudnorm=I=-18:TP=-2.0:LRA=9"
    ),
    # knock: triple short low percussive thump
    "knock": (
        "sine=frequency=160:duration=0.08[a];"
        "anullsrc=r=32000:d=0.12[s1];"
        "sine=frequency=150:duration=0.08[b];"
        "anullsrc=r=32000:d=0.12[s2];"
        "sine=frequency=155:duration=0.09[c];"
        "[a][s1][b][s2][c]concat=n=5:v=0:a=1,"
        "loudnorm=I=-18:TP=-2.0:LRA=9"
    ),
    # hello: welcoming two-tone motif
    "hello": (
        "sine=frequency=392:duration=0.22[a];"
        "sine=frequency=523.25:duration=0.34[b];"
        "[a][b]concat=n=2:v=0:a=1,"
        "afade=t=in:st=0:d=0.02,afade=t=out:st=0.40:d=0.14,"
        "loudnorm=I=-18:TP=-2.0:LRA=9"
    ),
    # anruf: longer polite melody placeholder
    "anruf": (
        "sine=frequency=440:duration=0.25[a];"
        "sine=frequency=493.88:duration=0.25[b];"
        "sine=frequency=587.33:duration=0.25[c];"
        "sine=frequency=659.25:duration=0.45[d];"
        "[a][b][c][d]concat=n=4:v=0:a=1,"
        "afade=t=in:st=0:d=0.02,afade=t=out:st=0.95:d=0.20,"
        "loudnorm=I=-18:TP=-2.0:LRA=9"
    ),
    # kunden: urgent high-low alert tone
    "kunden": (
        "sine=frequency=660:duration=0.18[a];"
        "sine=frequency=495:duration=0.18[b];"
        "sine=frequency=660:duration=0.28[c];"
        "[a][b][c]concat=n=3:v=0:a=1,"
        "afade=t=in:st=0:d=0.02,afade=t=out:st=0.50:d=0.12,"
        "loudnorm=I=-18:TP=-2.0:LRA=9"
    ),
}


def ensure_readme() -> None:
    SRC_AUDIO_DIR.mkdir(parents=True, exist_ok=True)
    readme = SRC_AUDIO_DIR / "README.txt"
    if not readme.exists():
        readme.write_text(
            "Marcell D'Avis Audio Source Folder\n"
            "==================================\n"
            "Place up to 5 clips here named:\n"
            "  dial.mp3, knock.mp3, hello.mp3 (or hallo.mp3), anruf.mp3, kunden.mp3\n"
            "(Supports .mp3, .wav, .ogg, .flac, .m4a, .aac, .opus.)\n"
            "Then run: python3 scripts/build_marcell_audio.py\n\n"
            "Missing clips synthesize neutral placeholder tones and write exact durations\n"
            "into src/main/resources/assets/hurens0hn-additions/marcell_audio_manifest.json.\n",
            encoding="utf-8",
        )


def resolve_source_clip(stems: list[str]) -> Path | None:
    if not SRC_AUDIO_DIR.exists():
        return None
    for stem in stems:
        for ext in sorted(SUPPORTED_EXTS):
            candidate = SRC_AUDIO_DIR / f"{stem}{ext}"
            if candidate.is_file():
                return candidate
    return None


def main() -> int:
    ensure_readme()
    OUT_SOUNDS_DIR.mkdir(parents=True, exist_ok=True)
    sound_entries: dict[str, object] = {}
    manifest_clips: dict[str, object] = {}

    for key, stems, subtitle_key, attenuation in CLIPS:
        out_path = OUT_SOUNDS_DIR / f"{key}.ogg"
        src = resolve_source_clip(stems)
        if src is not None:
            print(f"Converting {src.name} -> {out_path.name}")
            convert_to_mono_ogg(src, out_path)
        else:
            print(f"Missing source for '{key}', synthesizing placeholder -> {out_path.name}")
            synthesize_mono_ogg(PLACEHOLDER_FILTERS[key], out_path)

        dur_ms, dur_ticks = probe_duration_ms(out_path)
        sound_entries[f"marcell.{key}"] = {
            "subtitle": subtitle_key,
            "sounds": [
                {
                    "name": f"{MOD_ID}:marcell/{key}",
                    "attenuation_distance": attenuation,
                }
            ],
        }
        manifest_clips[key] = {
            "soundId": f"{MOD_ID}:marcell.{key}",
            "durationMs": dur_ms,
            "durationTicks": dur_ticks,
            "placeholder": src is None,
        }

    merge_sounds_json(SOUNDS_JSON, sound_entries)
    MANIFEST_JSON.write_text(json.dumps({"clips": manifest_clips}, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {MANIFEST_JSON} and merged Marcell sounds into {SOUNDS_JSON}")
    return 0


if __name__ == "__main__":
    sys.exit(main())

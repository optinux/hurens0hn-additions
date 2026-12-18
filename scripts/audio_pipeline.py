#!/usr/bin/env python3
"""
Shared ffmpeg/ffprobe audio pipeline for hurens0hn-additions.
Converts source audio clips to mono 32kHz OGG Vorbis with silence trimming and
EBU R128 loudness normalization, extracts exact durations via ffprobe, and merges
sound definitions non-destructively into sounds.json.
"""

from __future__ import annotations

import json
import math
import subprocess
from pathlib import Path

SUPPORTED_EXTS = {".mp3", ".wav", ".ogg", ".flac", ".m4a", ".aac", ".opus"}


def run_cmd(cmd: list[str]) -> str:
    result = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    if result.returncode != 0:
        raise RuntimeError(f"Command failed ({' '.join(cmd)}):\n{result.stderr}")
    return result.stdout.strip()


def convert_to_mono_ogg(src: Path, dst: Path) -> None:
    dst.parent.mkdir(parents=True, exist_ok=True)
    filter_chain = (
        "silenceremove=start_periods=1:start_duration=0.02:start_threshold=-45dB,"
        "areverse,"
        "silenceremove=start_periods=1:start_duration=0.02:start_threshold=-45dB,"
        "areverse,"
        "loudnorm=I=-16:TP=-1.5:LRA=11"
    )
    run_cmd([
        "ffmpeg", "-y", "-hide_banner", "-loglevel", "error",
        "-i", str(src),
        "-vn", "-ac", "1", "-ar", "32000",
        "-af", filter_chain,
        "-c:a", "libvorbis", "-q:a", "2",
        str(dst),
    ])


def synthesize_mono_ogg(filter_graph: str, dst: Path) -> None:
    dst.parent.mkdir(parents=True, exist_ok=True)
    run_cmd([
        "ffmpeg", "-y", "-hide_banner", "-loglevel", "error",
        "-f", "lavfi", "-i", "anullsrc=channel_layout=mono:sample_rate=32000",
        "-filter_complex", filter_graph,
        "-ac", "1", "-ar", "32000",
        "-c:a", "libvorbis", "-q:a", "2",
        str(dst),
    ])


def probe_duration_ms(ogg_path: Path) -> tuple[int, int]:
    """Return (duration_ms, duration_ticks) using ffprobe on the converted mono OGG."""
    raw = run_cmd([
        "ffprobe", "-v", "error",
        "-show_entries", "format=duration",
        "-of", "default=noprint_wrappers=1:nokey=1",
        str(ogg_path),
    ])
    sec = float(raw)
    duration_ms = max(1, int(round(sec * 1000.0)))
    duration_ticks = max(1, int(math.ceil(sec * 20.0)))
    return duration_ms, duration_ticks


def merge_sounds_json(sounds_json_path: Path, entries: dict[str, object]) -> None:
    existing: dict[str, object] = {}
    if sounds_json_path.exists():
        try:
            loaded = json.loads(sounds_json_path.read_text(encoding="utf-8"))
            if isinstance(loaded, dict):
                existing = loaded
        except Exception:
            existing = {}

    existing.update(entries)
    sounds_json_path.parent.mkdir(parents=True, exist_ok=True)
    sounds_json_path.write_text(json.dumps(existing, indent=2) + "\n", encoding="utf-8")

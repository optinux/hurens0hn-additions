#!/usr/bin/env python3
"""
Generate original stylized pixel-art draft assets for Marcell D'Avis:
- 64x64 player skin draft (receding medium-brown hair, stubble, white open-collar shirt, dark brown suit)
- 16x16 block textures & 3D block model/item definition for 1&1 Telefonanschluss
- 16x16 item texture, model, and 1.21.10 item definition for 1&1 Kundenakquise (corded phone)

Re-runnable: if assets-src/marcell/marcell_davis_skin.png exists, it is copied as an override
instead of the procedural draft; otherwise assets-src/marcell/marcell_davis_skin_draft.png is used.
"""

from __future__ import annotations

import json
import shutil
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources"
MOD_ID = "hurens0hn-additions"
ASSETS = RES / "assets" / MOD_ID
SRC_DIR = ROOT / "assets-src" / "marcell"

RGBA = tuple[int, int, int, int]
T: RGBA = (0, 0, 0, 0)


def encode_png(width: int, height: int, rows: list[list[RGBA]]) -> bytes:
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            r, g, b, a = rows[y][x]
            raw.extend((r & 0xFF, g & 0xFF, b & 0xFF, a & 0xFF))

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), 9)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


def write_png(path: Path, rows: list[list[RGBA]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    h = len(rows)
    w = len(rows[0])
    path.write_bytes(encode_png(w, h, rows))


def write_json(path: Path, obj: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def new_canvas(w: int, h: int, fill: RGBA = T) -> list[list[RGBA]]:
    return [[fill for _ in range(w)] for _ in range(h)]


def fill_rect(canvas: list[list[RGBA]], x: int, y: int, w: int, h: int, color: RGBA) -> None:
    for py in range(y, y + h):
        for px in range(x, x + w):
            canvas[py][px] = color


def grid_to_rows(grid: list[str], pal: dict[str, RGBA]) -> list[list[RGBA]]:
    h = len(grid)
    w = len(grid[0])
    rows = new_canvas(w, h)
    for dy, line in enumerate(grid):
        for dx, ch in enumerate(line):
            rows[dy][dx] = pal[ch]
    return rows


def hair_shade(x: int, y: int) -> RGBA:
    v = (x * 17 + y * 31) % 7
    if v in (0, 1):
        return (68, 44, 27, 255)
    if v in (2, 3, 4):
        return (94, 64, 43, 255)
    return (116, 80, 54, 255)


def build_marcell_skin() -> list[list[RGBA]]:
    c = new_canvas(64, 64, T)

    SKIN = (232, 180, 144, 255)
    SKIN_HI = (242, 198, 166, 255)
    SKIN_SH = (202, 148, 114, 255)
    STUBBLE = (188, 142, 114, 255)
    EYE = (74, 108, 138, 255)
    SCLERA = (245, 244, 240, 255)
    SMILE = (158, 92, 76, 255)
    LIP_HI = (212, 148, 126, 255)

    SUIT = (44, 38, 36, 255)
    SUIT_HI = (60, 53, 50, 255)
    SUIT_SH = (28, 24, 23, 255)
    SHIRT = (242, 245, 248, 255)
    SHIRT_SH = (212, 218, 226, 255)
    SHOE = (22, 19, 18, 255)
    WATCH = (160, 170, 184, 255)

    # ------------------------------------------------------------------
    # 1. HEAD BASE (8x8 faces) - receding medium-brown hair + slight stubble
    # ------------------------------------------------------------------
    # Top (8,0): front rows show skin temples, middle/back hair
    for py in range(8):
        for px in range(8):
            if py == 7 and 2 <= px <= 5:
                c[py][8 + px] = hair_shade(px, py)
            elif py == 6 and px in (0, 1, 6, 7):
                c[py][8 + px] = SKIN
            elif py == 7 and px in (0, 1, 6, 7):
                c[py][8 + px] = SKIN_HI
            elif py >= 5 and px in (1, 6):
                c[py][8 + px] = SKIN
            else:
                c[py][8 + px] = hair_shade(px, py)

    # Bottom (16,0)
    fill_rect(c, 16, 0, 8, 8, SKIN_SH)
    fill_rect(c, 17, 1, 6, 6, STUBBLE)

    # Right (0,8) & Left (16,8) & Back (24,8)
    for py in range(8):
        for px in range(8):
            c[8 + py][24 + px] = hair_shade(px, py)
            c[8 + py][px] = hair_shade(px, py)
            c[8 + py][16 + px] = hair_shade(px, py)
    # Ears/cheeks on sides (front lower region + subtle receding temple)
    fill_rect(c, 4, 10, 4, 6, SKIN)
    fill_rect(c, 5, 11, 1, 2, SKIN_SH)  # ear detail
    fill_rect(c, 16, 10, 4, 6, SKIN)
    fill_rect(c, 18, 11, 1, 2, SKIN_SH)
    c[15][4] = STUBBLE
    c[15][5] = STUBBLE
    c[15][6] = STUBBLE
    c[15][7] = STUBBLE
    c[15][16] = STUBBLE
    c[15][17] = STUBBLE
    c[15][18] = STUBBLE
    c[15][19] = STUBBLE

    # Front Face (8,8)
    fill_rect(c, 8, 8, 8, 8, SKIN)
    # Receding center hair peak + high forehead temples
    c[8][10] = hair_shade(2, 0)
    c[8][11] = hair_shade(3, 0)
    c[8][12] = hair_shade(4, 0)
    c[8][13] = hair_shade(5, 0)
    c[9][8] = SKIN_HI
    c[9][9] = SKIN_HI
    c[9][10] = SKIN_HI
    c[9][11] = hair_shade(3, 1)
    c[9][12] = hair_shade(4, 1)
    c[9][13] = SKIN_HI
    c[9][14] = SKIN_HI
    c[9][15] = SKIN_HI
    # Brows & smiling eyes
    c[10][9] = (92, 62, 42, 255)
    c[10][10] = (92, 62, 42, 255)
    c[10][13] = (92, 62, 42, 255)
    c[10][14] = (92, 62, 42, 255)
    c[11][9] = SCLERA
    c[11][10] = EYE
    c[11][13] = EYE
    c[11][14] = SCLERA
    # Nose & cheek dimples
    c[12][11] = SKIN_HI
    c[12][12] = SKIN_SH
    # Friendly salesman smirk & stubble jaw
    c[13][10] = SMILE
    c[13][11] = LIP_HI
    c[13][12] = LIP_HI
    c[13][13] = SMILE
    for x in range(8, 16):
        c[15][x] = STUBBLE
    c[14][8] = STUBBLE
    c[14][15] = STUBBLE

    # Subtle outer brow/hairline depth on hat layer
    c[8][43] = hair_shade(3, 0)
    c[8][44] = hair_shade(4, 0)

    # ------------------------------------------------------------------
    # 2. TORSO: Dark Charcoal Suit Jacket over Open-Collar White Dress Shirt
    # ------------------------------------------------------------------
    fill_rect(c, 20, 16, 8, 4, SUIT)      # shoulder top
    fill_rect(c, 22, 16, 4, 4, SHIRT)     # shirt collar top
    fill_rect(c, 23, 18, 2, 2, SKIN)      # neck base
    fill_rect(c, 28, 16, 8, 4, SUIT_SH)   # bottom
    fill_rect(c, 16, 20, 4, 12, SUIT_SH)  # right side
    fill_rect(c, 28, 20, 4, 12, SUIT_SH)  # left side
    fill_rect(c, 32, 20, 8, 12, SUIT)     # back
    fill_rect(c, 20, 20, 8, 12, SUIT)     # front suit jacket base

    # Vertical suit seams
    for y in range(20, 32):
        c[y][20] = SUIT_HI
        c[y][27] = SUIT_HI
        c[y][32] = SUIT_SH
        c[y][39] = SUIT_SH

    # Crisp white open-collar shirt V-opening down center front (x=22..25)
    for y in range(20, 29):
        c[y][23] = SHIRT
        c[y][24] = SHIRT
    for y in range(20, 26):
        c[y][22] = SHIRT_SH if y > 22 else SHIRT
        c[y][25] = SHIRT_SH if y > 22 else SHIRT
    # Open skin neck top
    c[20][23] = SKIN
    c[20][24] = SKIN
    # Jacket lapels & single lower suit button
    for y in range(20, 27):
        c[y][21] = SUIT_HI
        c[y][26] = SUIT_HI
    c[29][23] = SUIT_SH
    c[29][24] = SUIT_HI

    # Jacket overlay: raised shirt collar & suit lapels
    c[36][22] = SHIRT
    c[36][25] = SHIRT
    c[37][22] = SHIRT_SH
    c[37][25] = SHIRT_SH
    c[38][21] = SUIT_HI
    c[38][26] = SUIT_HI
    c[39][21] = SUIT_HI
    c[39][26] = SUIT_HI

    # ------------------------------------------------------------------
    # 3. ARMS (4x12x4 wide): Dark Suit Sleeves + White Cuffs + Hands + Watch
    # ------------------------------------------------------------------
    def draw_arm(top_x: int, top_y: int, face_x: int, face_y: int, has_watch: bool) -> None:
        fill_rect(c, top_x, top_y, 4, 4, SUIT)
        fill_rect(c, top_x + 4, top_y, 4, 4, SKIN_SH)
        fill_rect(c, face_x, face_y, 16, 9, SUIT)
        fill_rect(c, face_x, face_y + 9, 16, 1, SHIRT)   # white shirt cuff
        fill_rect(c, face_x, face_y + 10, 16, 2, SKIN)   # hands
        for sx in range(face_x, face_x + 16):
            if sx % 4 == 0:
                c[face_y + 2][sx] = SUIT_HI
            elif sx % 4 == 3:
                c[face_y + 5][sx] = SUIT_SH
                c[face_y + 11][sx] = SKIN_SH
        if has_watch:
            c[face_y + 10][face_x + 4] = WATCH
            c[face_y + 10][face_x + 5] = WATCH

    draw_arm(44, 16, 40, 20, False)
    draw_arm(36, 48, 32, 52, True)

    # ------------------------------------------------------------------
    # 4. LEGS (4x12x4): Matching Dark Brown Suit Trousers & Dress Shoes
    # ------------------------------------------------------------------
    def draw_leg(top_x: int, top_y: int, face_x: int, face_y: int) -> None:
        fill_rect(c, top_x, top_y, 4, 4, SUIT)
        fill_rect(c, top_x + 4, top_y, 4, 4, SHOE)
        fill_rect(c, face_x, face_y, 16, 10, SUIT)
        for py in range(face_y, face_y + 10):
            for px in range(face_x, face_x + 16):
                if (px - face_x) % 4 == 1:
                    c[py][px] = SUIT_HI if py % 2 == 0 else SUIT
                elif (px - face_x) % 4 == 3:
                    c[py][px] = SUIT_SH
        fill_rect(c, face_x, face_y + 10, 16, 2, SHOE)

    draw_leg(4, 16, 0, 20)
    draw_leg(20, 48, 16, 52)
    return c


def generate_block_and_item_assets() -> None:
    # 1. Generic parody phone jack housing side & face textures
    socket_pal = {
        ".": T,
        "O": (96, 94, 90, 255),     # dark plastic border
        "C": (236, 232, 224, 255),  # cream faceplate
        "H": (248, 246, 240, 255),  # highlight bevel
        "S": (196, 191, 182, 255),  # shadow bevel
        "P": (34, 38, 46, 255),     # recessed TAE/RJ11 port
        "G": (56, 214, 108, 255),   # status LED green
        "B": (45, 98, 210, 255),    # generic parody blue accent stripe
    }
    write_png(
        ASSETS / "textures/block/telefonanschluss_front.png",
        grid_to_rows(
            [
                "OOOOOOOOOOOOOOOO",
                "OHHHHHHHHHHHHHSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCBBBBBBBBCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCPPCCCCPPCCSO",
                "OHCCPPCCCCPPCCSO",
                "OHCCPPCCCCPPCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCPPCCCCPPCCSO",
                "OHCCPPCCCCPPCCSO",
                "OHCCCCGCCGCCCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHSSSSSSSSSSSSSO",
                "OSSSSSSSSSSSSSSO",
                "OOOOOOOOOOOOOOOO",
            ],
            socket_pal,
        ),
    )
    write_png(
        ASSETS / "textures/block/telefonanschluss_side.png",
        grid_to_rows(
            [
                "OOOOOOOOOOOOOOOO",
                "OHHHHHHHHHHHHHSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCBBBBBBBBCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHCCCCCCCCCCCCSO",
                "OHSSSSSSSSSSSSSO",
                "OSSSSSSSSSSSSSSO",
                "OOOOOOOOOOOOOOOO",
            ],
            socket_pal,
        ),
    )

    # 3D Telefonanschluss model resting flush at bottom [3..13, 0..3.5, 3..13] so FLOOR & WALL rotations align cleanly
    write_json(
        ASSETS / "models/block/telefonanschluss.json",
        {
            "parent": "minecraft:block/block",
            "textures": {
                "front": f"{MOD_ID}:block/telefonanschluss_front",
                "side": f"{MOD_ID}:block/telefonanschluss_side",
                "particle": f"{MOD_ID}:block/telefonanschluss_front",
            },
            "elements": [
                {
                    "from": [3, 0, 3],
                    "to": [13, 3.5, 13],
                    "faces": {
                        "up": {"uv": [0, 0, 16, 16], "texture": "#front"},
                        "down": {"uv": [0, 0, 16, 16], "texture": "#side"},
                        "north": {"uv": [0, 0, 16, 16], "texture": "#side"},
                        "south": {"uv": [0, 0, 16, 16], "texture": "#side"},
                        "west": {"uv": [0, 0, 16, 16], "texture": "#side"},
                        "east": {"uv": [0, 0, 16, 16], "texture": "#side"},
                    },
                }
            ],
        },
    )
    write_json(
        ASSETS / "items/telefonanschluss.json",
        {"model": {"type": "minecraft:model", "model": f"{MOD_ID}:block/telefonanschluss"}},
    )

    # 2. Corded phone item icon ("1&1 Kundenakquise") - generic parody blue handset & cable
    phone_pal = {
        ".": T,
        "O": (20, 32, 66, 255),     # dark navy outline
        "B": (42, 92, 206, 255),    # classic sapphire blue body
        "H": (88, 140, 242, 255),   # bright highlight
        "D": (28, 60, 148, 255),    # deep blue shadow
        "W": (228, 234, 244, 255),  # keypad / screen buttons
        "C": (48, 54, 66, 255),     # coiled cord
        "G": (64, 224, 118, 255),   # active call LED
    }
    write_png(
        ASSETS / "textures/item/kundenakquise.png",
        grid_to_rows(
            [
                "................",
                "....OOOOOO......",
                "...OHHBBBBBO....",
                "..OBBBOOOOBBO...",
                "..OBO......OO...",
                "..OBO....OOO....",
                "..OBO..OOHHHO...",
                "..OBO..OBWWBO...",
                "..OBBO.OBGWBO...",
                "...OBO.OBWWBO...",
                "...OCO.OBBBDO...",
                "....OCOODDDDO...",
                "...OCO.OOOOOO...",
                "....OCCO........",
                ".....OO.........",
                "................",
            ],
            phone_pal,
        ),
    )
    write_json(
        ASSETS / "models/item/kundenakquise.json",
        {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"{MOD_ID}:item/kundenakquise"},
        },
    )
    write_json(
        ASSETS / "items/kundenakquise.json",
        {"model": {"type": "minecraft:model", "model": f"{MOD_ID}:item/kundenakquise"}},
    )

    # 3. Red Deluxe wired phone icon ("1&1 Kundenakquise Deluxe")
    deluxe_pal = {
        ".": T,
        "O": (72, 12, 16, 255),     # dark crimson outline
        "B": (196, 30, 38, 255),    # fiery red body
        "H": (244, 82, 74, 255),    # bright red highlight
        "D": (136, 18, 24, 255),    # deep red shadow
        "W": (248, 212, 72, 255),   # gold keypad / trim
        "C": (48, 54, 66, 255),     # coiled cord
        "G": (255, 164, 38, 255),   # glowing alert LED
    }
    write_png(
        ASSETS / "textures/item/kundenakquise_deluxe.png",
        grid_to_rows(
            [
                "................",
                "....OOOOOO......",
                "...OHHBBBBBO....",
                "..OBBBOOOOBBO...",
                "..OBO......OO...",
                "..OBO....OOO....",
                "..OBO..OOHHHO...",
                "..OBO..OBWWBO...",
                "..OBBO.OBGWBO...",
                "...OBO.OBWWBO...",
                "...OCO.OBBBDO...",
                "....OCOODDDDO...",
                "...OCO.OOOOOO...",
                "....OCCO........",
                ".....OO.........",
                "................",
            ],
            deluxe_pal,
        ),
    )
    write_json(
        ASSETS / "models/item/kundenakquise_deluxe.json",
        {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"{MOD_ID}:item/kundenakquise_deluxe"},
        },
    )
    write_json(
        ASSETS / "items/kundenakquise_deluxe.json",
        {"model": {"type": "minecraft:model", "model": f"{MOD_ID}:item/kundenakquise_deluxe"}},
    )


def main() -> None:
    SRC_DIR.mkdir(parents=True, exist_ok=True)
    draft_skin_path = SRC_DIR / "marcell_davis_skin_draft.png"
    override_skin_path = SRC_DIR / "marcell_davis_skin.png"
    runtime_skin_path = ASSETS / "textures/entity/marcell_davis.png"

    skin_rows = build_marcell_skin()
    write_png(draft_skin_path, skin_rows)

    runtime_skin_path.parent.mkdir(parents=True, exist_ok=True)
    if override_skin_path.exists():
        shutil.copy2(override_skin_path, runtime_skin_path)
    else:
        shutil.copy2(draft_skin_path, runtime_skin_path)

    (SRC_DIR / "README.txt").write_text(
        "Marcell D'Avis Skin Draft\n"
        "=========================\n"
        "marcell_davis_skin_draft.png is a procedurally generated 64x64 Minecraft skin draft.\n"
        "To replace it with your own edited skin:\n"
        "1. Open marcell_davis_skin_draft.png in a skin editor.\n"
        "2. Save your finished 64x64 skin here as 'marcell_davis_skin.png'.\n"
        "3. Run: python3 scripts/generate_marcell_assets.py\n"
        "(Or overwrite src/main/resources/assets/hurens0hn-additions/textures/entity/marcell_davis.png directly.)\n",
        encoding="utf-8",
    )

    generate_block_and_item_assets()
    print(f"Generated Marcell assets in {ASSETS} and draft skin in {draft_skin_path}")


if __name__ == "__main__":
    main()

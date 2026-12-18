#!/usr/bin/env python3
"""
Generate original stylized pixel-art draft assets for Atze Schröder:
- 64x64 player skin draft (curly brown afro, tinted aviator glasses, red polo shirt, dark jeans)
- 16x16 item textures & 1.21.10 item definitions/models for bruzzler, atze_red_shirt, atze_wig
- 64x32 humanoid equipment textures & 1.21.10 equipment JSONs for atze_red_shirt and atze_wig

Re-runnable: if assets-src/atze/atze_schroeder_skin.png exists, it is copied as an override
instead of the procedural draft; otherwise assets-src/atze/atze_schroeder_skin_draft.png is used.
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
SRC_DIR = ROOT / "assets-src" / "atze"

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


def paint_grid(canvas: list[list[RGBA]], ox: int, oy: int, grid: list[str], pal: dict[str, RGBA]) -> None:
    for dy, row in enumerate(grid):
        for dx, ch in enumerate(row):
            c = pal[ch]
            canvas[oy + dy][ox + dx] = c


def grid_to_rows(grid: list[str], pal: dict[str, RGBA]) -> list[list[RGBA]]:
    h = len(grid)
    w = len(grid[0])
    c = new_canvas(w, h)
    paint_grid(c, 0, 0, grid, pal)
    return c


def curly_hair_color(x: int, y: int) -> RGBA:
    # Deterministic organic curl cluster pattern in medium chestnut brown
    val = ((x * 13 + y * 29) ^ (x * y * 7 + 11)) % 11
    if val in (0, 1, 2):
        return (74, 45, 22, 255)   # deep curl shadow
    if val in (3, 4, 5, 6):
        return (108, 68, 34, 255)  # medium brown base
    if val in (7, 8, 9):
        return (132, 86, 44, 255)  # warm curl midtone
    return (160, 109, 60, 255)     # fluffy highlight


def fill_curly_box(canvas: list[list[RGBA]], x: int, y: int, w: int, h: int, seed_ox: int = 0, seed_oy: int = 0) -> None:
    for py in range(h):
        for px in range(w):
            canvas[y + py][x + px] = curly_hair_color(px + seed_ox, py + seed_oy)


def build_atze_skin() -> list[list[RGBA]]:
    c = new_canvas(64, 64, T)

    # Palette
    SKIN = (229, 175, 134, 255)
    SKIN_HI = (241, 193, 154, 255)
    SKIN_SH = (198, 140, 102, 255)
    EYE = (48, 38, 34, 255)
    SCLERA = (245, 240, 236, 255)
    TEETH = (244, 238, 232, 255)
    SMILE = (146, 78, 64, 255)

    RED = (188, 32, 38, 255)
    RED_HI = (214, 46, 52, 255)
    RED_SH = (138, 20, 25, 255)
    RED_DK = (108, 15, 19, 255)
    GOLD = (242, 196, 66, 255)
    WHITE = (245, 245, 245, 255)
    BTN = (232, 212, 212, 255)

    BELT = (42, 38, 46, 255)
    BUCKLE = (196, 202, 212, 255)

    JEAN = (50, 58, 72, 255)
    JEAN_HI = (68, 78, 96, 255)
    JEAN_SH = (34, 40, 51, 255)
    SHOE = (32, 34, 40, 255)
    SOLE = (165, 170, 180, 255)

    METAL = (188, 198, 212, 255)
    METAL_DK = (118, 128, 142, 255)
    LENS_A = (138, 184, 235, 185)  # Light sky/violet aviator tint
    LENS_B = (160, 166, 238, 180)
    LENS_HI = (228, 244, 255, 220)

    # ------------------------------------------------------------------
    # 1. HEAD BASE (8x8 faces)
    # ------------------------------------------------------------------
    # Top (8,0), Sides (0,8 & 16,8), Back (24,8): chestnut curly hair
    fill_curly_box(c, 8, 0, 8, 8, 3, 5)
    fill_curly_box(c, 0, 8, 8, 8, 9, 2)
    fill_curly_box(c, 16, 8, 8, 8, 1, 7)
    fill_curly_box(c, 24, 8, 8, 8, 6, 4)
    # Bottom of head (16,0): neck shadow & skin
    fill_rect(c, 16, 0, 8, 8, SKIN_SH)
    fill_rect(c, 17, 1, 6, 6, SKIN)

    # Sideburns / cheek reveal on Right (0,8) & Left (16,8)
    for ry in range(10, 15):
        c[ry][6] = SKIN
        c[ry][7] = SKIN
        c[ry][16] = SKIN
        c[ry][17] = SKIN
    c[14][5] = SKIN
    c[14][18] = SKIN

    # Front Face (8,8)
    fill_rect(c, 8, 8, 8, 8, SKIN)
    # Top hairline curls
    for x in range(8, 16):
        c[8][x] = curly_hair_color(x, 0)
        if x in (8, 9, 11, 14, 15):
            c[9][x] = curly_hair_color(x, 1)
    # Eyebrows & expressive eyes behind glasses
    c[10][9] = (86, 54, 28, 255)
    c[10][10] = (86, 54, 28, 255)
    c[10][13] = (86, 54, 28, 255)
    c[10][14] = (86, 54, 28, 255)
    c[11][9] = SCLERA
    c[11][10] = EYE
    c[11][13] = EYE
    c[11][14] = SCLERA
    # Nose bridge highlight & shadow
    c[12][11] = SKIN_HI
    c[12][12] = SKIN_SH
    # Rosy grin/smile
    c[14][10] = SMILE
    c[14][11] = TEETH
    c[14][12] = TEETH
    c[14][13] = SMILE
    c[15][11] = SKIN_SH
    c[15][12] = SKIN_SH

    # ------------------------------------------------------------------
    # 2. HAT OVERLAY (32..63, 0..15): Afro Wig + Aviator Sunglasses
    # ------------------------------------------------------------------
    # Top (40,0) & Back (56,8): thick curly afro crown
    fill_curly_box(c, 40, 0, 8, 8, 12, 3)
    fill_curly_box(c, 56, 8, 8, 8, 4, 8)
    # Punch a few edge corners on Bottom/corners for fluffy silhouette
    for px, py in ((40, 0), (47, 0), (40, 7), (47, 7), (56, 15), (63, 15)):
        c[py][px] = T

    # Right side (32,8) & Left side (48,8): voluminous curly hair + glasses temple bars
    fill_curly_box(c, 32, 8, 8, 8, 2, 11)
    fill_curly_box(c, 48, 8, 8, 8, 7, 13)
    # Open lower front cheek edge so face shows cleanly on sides
    for ry in range(11, 16):
        c[ry][39] = T
        c[ry][38] = T if ry >= 12 else c[ry][38]
        c[ry][48] = T
        c[ry][49] = T if ry >= 12 else c[ry][49]
    c[15][32] = T
    c[15][55] = T
    # Glasses temple stems going back across temples
    for x in range(36, 40):
        c[11][x] = METAL_DK
    for x in range(48, 52):
        c[11][x] = METAL_DK

    # Front Hat Overlay (40,8): curly bangs across top + aviator glasses
    fill_curly_box(c, 40, 8, 8, 2, 5, 1)  # rows y=8,9 fluffy afro fringe
    c[10][40] = curly_hair_color(0, 2)
    c[10][47] = curly_hair_color(7, 2)
    # Metal double bridge & frame top bar
    c[10][41] = METAL
    c[10][42] = METAL
    c[10][43] = METAL_DK
    c[10][44] = METAL_DK
    c[10][45] = METAL
    c[10][46] = METAL
    # Tinted translucent aviator lenses
    c[11][41] = LENS_HI
    c[11][42] = LENS_A
    c[11][43] = METAL
    c[11][44] = LENS_HI
    c[11][45] = LENS_B
    c[12][41] = LENS_B
    c[12][42] = LENS_A
    c[12][44] = LENS_A
    c[12][45] = LENS_B
    c[12][46] = METAL_DK
    c[11][46] = LENS_A
    c[13][41] = LENS_A
    c[13][42] = LENS_B
    c[13][45] = LENS_B
    c[13][46] = LENS_A

    # ------------------------------------------------------------------
    # 3. TORSO: Red Polo Shirt + Collar/Placket Overlay
    # ------------------------------------------------------------------
    # Base faces: Top (20,16 8x4), Right (16,20 4x12), Front (20,20 8x12), Left (28,20 4x12), Back (32,20 8x12)
    fill_rect(c, 20, 16, 8, 4, RED)
    fill_rect(c, 22, 17, 4, 3, SKIN)  # neck opening
    fill_rect(c, 28, 16, 8, 4, BELT)  # torso bottom
    fill_rect(c, 16, 20, 4, 11, RED_SH)
    fill_rect(c, 28, 20, 4, 11, RED_SH)
    fill_rect(c, 20, 20, 8, 11, RED)
    fill_rect(c, 32, 20, 8, 11, RED)

    # Shirt vertical shading & subtle folds
    for py in range(21, 31):
        c[py][20] = RED_HI
        c[py][27] = RED_SH
        c[py][32] = RED_SH
        c[py][39] = RED_SH
    # Open V-neck + polo placket on Front (20,20)
    c[20][23] = SKIN
    c[20][24] = SKIN
    c[21][23] = RED_DK
    c[21][24] = BTN
    c[22][23] = RED_SH
    c[22][24] = RED_DK
    c[23][23] = RED_SH
    c[23][24] = BTN
    c[24][23] = RED_SH
    c[24][24] = RED_DK
    # Left-chest emblem badge (wearer's left = viewer's right, x=25..26, y=23..24)
    c[23][25] = GOLD
    c[23][26] = WHITE
    c[24][25] = WHITE
    c[24][26] = GOLD
    # Belt row (y=31)
    fill_rect(c, 16, 31, 24, 1, BELT)
    c[31][23] = BUCKLE
    c[31][24] = BUCKLE

    # Jacket Overlay (16..39, 32..47): 3D popped polo collar & hem trim
    for x in range(21, 27):
        c[36][x] = RED_HI if x not in (23, 24) else T
    c[36][22] = RED_HI
    c[37][22] = RED_SH
    c[36][25] = RED_HI
    c[37][25] = RED_SH
    for x in range(33, 39):
        c[36][x] = RED_HI
    # Overlay chest badge & crisp hem
    c[39][25] = GOLD
    c[39][26] = WHITE
    for x in range(20, 28):
        c[46][x] = RED_DK
    for x in range(32, 40):
        c[46][x] = RED_DK

    # ------------------------------------------------------------------
    # 4. ARMS (4x12x4 wide): Short Red Polo Sleeves + Warm Forearms
    # ------------------------------------------------------------------
    def draw_arm(top_x: int, top_y: int, face_x: int, face_y: int, side: str) -> None:
        # Top shoulder
        fill_rect(c, top_x, top_y, 4, 4, RED)
        # Bottom hand
        fill_rect(c, top_x + 4, top_y, 4, 4, SKIN_SH)
        # Outer/Front/Inner/Back strip (width 16, height 12)
        fill_rect(c, face_x, face_y, 16, 6, RED)
        fill_rect(c, face_x, face_y + 5, 16, 1, RED_DK)  # sleeve cuff
        fill_rect(c, face_x, face_y + 6, 16, 6, SKIN)
        for sx in range(face_x, face_x + 16):
            if sx % 4 == 0:
                c[face_y + 1][sx] = RED_HI
                c[face_y + 7][sx] = SKIN_HI
            if sx % 4 == 3:
                c[face_y + 3][sx] = RED_SH
                c[face_y + 10][sx] = SKIN_SH
        # Wristwatch accent on left forearm
        if side == "left":
            for sx in range(face_x + 4, face_x + 10):
                c[face_y + 9][sx] = METAL_DK
            c[face_y + 9][face_x + 5] = GOLD

    # Right arm (44,16 / 40,20) & Left arm (36,48 / 32,52)
    draw_arm(44, 16, 40, 20, "right")
    draw_arm(36, 48, 32, 52, "left")

    # Sleeve overlays (cuff rim depth)
    for x in range(40, 56):
        c[40][x] = RED_HI
        c[41][x] = RED_SH
    for x in range(48, 64):
        c[56][x] = RED_HI
        c[57][x] = RED_SH

    # ------------------------------------------------------------------
    # 5. LEGS (4x12x4): Dark Charcoal Jeans + Casual Sneakers
    # ------------------------------------------------------------------
    def draw_leg(top_x: int, top_y: int, face_x: int, face_y: int) -> None:
        fill_rect(c, top_x, top_y, 4, 4, JEAN)
        fill_rect(c, top_x + 4, top_y, 4, 4, SHOE)
        fill_rect(c, face_x, face_y, 16, 10, JEAN)
        # Subtle denim texture/seams
        for py in range(face_y, face_y + 10):
            for px in range(face_x, face_x + 16):
                if (px - face_x) % 4 == 1 and py % 3 == 0:
                    c[py][px] = JEAN_HI
                elif (px - face_x) % 4 == 3:
                    c[py][px] = JEAN_SH
        # Sneakers & light sole
        fill_rect(c, face_x, face_y + 10, 16, 1, SHOE)
        fill_rect(c, face_x, face_y + 11, 16, 1, SOLE)

    draw_leg(4, 16, 0, 20)
    draw_leg(20, 48, 16, 52)
    # Jeans cuffs in pants overlays
    for x in range(0, 16):
        c[45][x] = JEAN_SH
        c[61][x] = JEAN_SH

    return c


def build_shirt_equipment() -> list[list[RGBA]]:
    """64x32 humanoid armor layer1 for Atze's Red Shirt (torso + short sleeves, leg area transparent)."""
    c = new_canvas(64, 32, T)
    RED = (190, 32, 38, 255)
    RED_HI = (218, 48, 54, 255)
    RED_SH = (140, 20, 25, 255)
    RED_DK = (108, 15, 19, 255)
    GOLD = (242, 196, 66, 255)
    WHITE = (245, 245, 245, 255)
    BTN = (232, 212, 212, 255)

    # Torso: Top (20,16 8x4), Bottom (28,16 8x4), Sides/Front/Back (16..39, 20..31)
    fill_rect(c, 20, 16, 8, 4, RED)
    fill_rect(c, 22, 17, 4, 3, T)  # collar neck cutout
    fill_rect(c, 28, 16, 8, 4, RED_DK)
    fill_rect(c, 16, 20, 4, 12, RED_SH)
    fill_rect(c, 28, 20, 4, 12, RED_SH)
    fill_rect(c, 20, 20, 8, 12, RED)
    fill_rect(c, 32, 20, 8, 12, RED)

    # Collar, V-neck notch, buttons & emblem on chestplate front (20,20)
    c[20][23] = T
    c[20][24] = T
    c[20][22] = RED_HI
    c[20][25] = RED_HI
    c[21][23] = RED_DK
    c[21][24] = BTN
    c[22][23] = RED_SH
    c[22][24] = RED_DK
    c[23][23] = RED_SH
    c[23][24] = BTN
    c[24][23] = RED_SH
    c[24][24] = RED_DK
    # Chest emblem
    c[23][25] = GOLD
    c[23][26] = WHITE
    c[24][25] = WHITE
    c[24][26] = GOLD
    # Bottom hem
    fill_rect(c, 16, 31, 24, 1, RED_DK)

    # Arms (mirrored from 40..55, 16..31): short red polo sleeves (rows y=20..25), lower arms transparent
    fill_rect(c, 44, 16, 4, 4, RED)
    fill_rect(c, 40, 20, 16, 6, RED)
    fill_rect(c, 40, 25, 16, 1, RED_DK)
    for x in (40, 44, 48, 52):
        c[21][x] = RED_HI
        c[22][x] = RED_HI
    return c


def build_wig_equipment() -> list[list[RGBA]]:
    """64x32 humanoid armor layer1 for Atze's Curly Wig (head cuboid 0..31, 0..15)."""
    c = new_canvas(64, 32, T)
    # Top (8,0 8x8), Right (0,8 8x8), Left (16,8 8x8), Back (24,8 8x8)
    fill_curly_box(c, 8, 0, 8, 8, 2, 4)
    fill_curly_box(c, 0, 8, 8, 8, 7, 1)
    fill_curly_box(c, 16, 8, 8, 8, 3, 6)
    fill_curly_box(c, 24, 8, 8, 8, 11, 2)
    # Front (8,8 8x8): big fluffy curly fringe across top & framing sideburns, open window in center for player face!
    fill_curly_box(c, 8, 8, 8, 3, 5, 0)
    c[10][11] = curly_hair_color(3, 2)
    c[10][12] = curly_hair_color(4, 2)
    for ry in range(11, 15):
        c[ry][8] = curly_hair_color(0, ry)
        c[ry][15] = curly_hair_color(7, ry)
    # Trim lower cheek corners cleanly so wig looks naturally rounded
    for px, py in ((0, 15), (7, 15), (16, 15), (23, 15), (24, 15), (31, 15)):
        c[py][px] = T
    c[14][7] = T
    c[15][6] = T
    c[14][16] = T
    c[15][17] = T
    return c


def build_pants_equipment() -> list[list[RGBA]]:
    """64x32 humanoid_leggings armor texture for Atze's Charcoal Jeans + Silver Belt Buckle."""
    c = new_canvas(64, 32, T)
    JEAN = (50, 58, 72, 255)
    JEAN_HI = (72, 82, 102, 255)
    JEAN_SH = (34, 40, 51, 255)
    BELT = (38, 34, 42, 255)
    BUCKLE = (204, 210, 222, 255)

    # Leg top cap (4..7, 16..19) & leg shaft (0..15, 20..29)
    fill_rect(c, 4, 16, 4, 4, JEAN)
    fill_rect(c, 0, 20, 16, 10, JEAN)
    for py in range(20, 30):
        for px in range(16):
            if px % 4 == 1 and py % 3 == 0:
                c[py][px] = JEAN_HI
            elif px % 4 == 3:
                c[py][px] = JEAN_SH
    fill_rect(c, 0, 29, 16, 1, JEAN_SH)

    # Waist / hip section on torso UV (16..39, 27..31) + pelvis bottom (28..35, 16..19)
    fill_rect(c, 16, 27, 24, 2, BELT)
    c[27][23] = BUCKLE
    c[27][24] = BUCKLE
    c[28][23] = BUCKLE
    c[28][24] = BUCKLE
    fill_rect(c, 16, 29, 24, 3, JEAN)
    fill_rect(c, 28, 16, 8, 4, JEAN_SH)
    return c


def build_shoes_equipment() -> list[list[RGBA]]:
    """64x32 humanoid armor layer1 for Atze's Sneakers (legs lower ankle + sole)."""
    c = new_canvas(64, 32, T)
    SHOE = (32, 34, 42, 255)
    SHOE_HI = (58, 62, 74, 255)
    LACE = (228, 232, 240, 255)
    SOLE = (182, 186, 196, 255)

    # Bottom cap of foot (8..11, 16..19)
    fill_rect(c, 8, 16, 4, 4, SOLE)
    # Sneaker upper around ankle/foot (0..15, 28..30) and light rubber sole (y=31)
    fill_rect(c, 0, 28, 16, 3, SHOE)
    for x in (0, 4, 8, 12):
        c[28][x] = SHOE_HI
    c[29][5] = LACE
    c[29][6] = LACE
    fill_rect(c, 0, 31, 16, 1, SOLE)
    return c


def generate_item_textures() -> None:
    # 1. bruzzler.png (grilled bratwurst sausage with savory char marks + small tray highlight)
    bruzzler_pal = {
        ".": T,
        "O": (72, 34, 18, 255),    # dark outline
        "B": (176, 88, 42, 255),   # roasted golden brown
        "L": (222, 134, 72, 255),  # juicy warm highlight
        "S": (244, 182, 116, 255), # glossy highlight
        "C": (106, 46, 22, 255),   # grill sear stripe
    }
    write_png(
        ASSETS / "textures/item/bruzzler.png",
        grid_to_rows(
            [
                "................",
                "...........OO...",
                "..........OBBO..",
                ".........OBSBOO.",
                "........OBCLBO..",
                ".......OBBLBO...",
                "......OBSBOO....",
                ".....OBCLBO.....",
                "....OBBLBO......",
                "...OBSBOO.......",
                "..OBCLBO........",
                "..OBLBO.........",
                "..OBBO..........",
                "...OO...........",
                "................",
                "................",
            ],
            bruzzler_pal,
        ),
    )

    # 2. atze_red_shirt.png (iconic crimson red polo shirt item icon with gold/white chest badge)
    shirt_pal = {
        ".": T,
        "O": (74, 10, 14, 255),
        "D": (136, 20, 26, 255),
        "R": (192, 34, 40, 255),
        "H": (224, 62, 68, 255),
        "N": (226, 174, 136, 255),
        "B": (236, 224, 220, 255),
        "G": (244, 198, 68, 255),
    }
    write_png(
        ASSETS / "textures/item/atze_red_shirt.png",
        grid_to_rows(
            [
                "................",
                "....OOO..OOO....",
                "...OHHROORHHO...",
                "..ORHHRNNRHHRO..",
                ".ORRHRRDRRHRRRO.",
                ".ORDRRRBRRRRGDRO",
                ".OODOORRRRRRRODO",
                "....OORDRRROO...",
                "....ORRBRRRO....",
                "....ORRRRRRO....",
                "....ORRHRRRO....",
                "....ORRRRRRO....",
                "....ORRRRRRO....",
                "....ODDDDDDO....",
                ".....OOOOOO.....",
                "................",
            ],
            shirt_pal,
        ),
    )

    # 3. atze_wig.png (fluffy curly medium-brown afro wig icon)
    wig_pal = {
        ".": T,
        "O": (48, 28, 12, 255),
        "D": (76, 46, 22, 255),
        "M": (110, 70, 36, 255),
        "L": (138, 90, 48, 255),
        "H": (166, 114, 64, 255),
    }
    write_png(
        ASSETS / "textures/item/atze_wig.png",
        grid_to_rows(
            [
                "................",
                ".....OOOOOO.....",
                "...OOHLLLLHOO...",
                "..OHLMMDMMLMHO..",
                ".OMLHMMDMMMMLLO.",
                ".OLMDMLHMDMLMMO.",
                ".OMMMMDDDDMMMMO.",
                ".ODLMODDDDOMDLO.",
                ".OMDO......ODMO.",
                "..OO........OO..",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
            ],
            wig_pal,
        ),
    )

    # 4. atze_pants.png (dark charcoal jeans + silver belt buckle)
    pants_pal = {
        ".": T,
        "O": (18, 22, 28, 255),
        "B": (42, 36, 40, 255),
        "M": (212, 218, 228, 255),
        "D": (34, 40, 52, 255),
        "J": (52, 60, 76, 255),
        "H": (76, 88, 110, 255),
    }
    write_png(
        ASSETS / "textures/item/atze_pants.png",
        grid_to_rows(
            [
                "................",
                "...OOOOOOOOOO...",
                "...OBBBMMBBBO...",
                "...OJJJDDJJJO...",
                "...OJHJOOJHJO...",
                "...OJJO..OJJO...",
                "...OJJO..OJJO...",
                "...OHJO..OJHO...",
                "...OJDO..ODJO...",
                "...OJJO..OJJO...",
                "...OJHJ..JHJO...",
                "...OJJO..OJJO...",
                "...ODDO..ODDO...",
                "...OOOO..OOOO...",
                "................",
                "................",
            ],
            pants_pal,
        ),
    )

    # 5. atze_shoes.png (dark charcoal casual sneakers with crisp white soles & laces)
    shoes_pal = {
        ".": T,
        "O": (16, 18, 22, 255),
        "D": (32, 34, 42, 255),
        "H": (62, 66, 78, 255),
        "L": (232, 236, 244, 255),
        "S": (186, 190, 200, 255),
    }
    write_png(
        ASSETS / "textures/item/atze_shoes.png",
        grid_to_rows(
            [
                "................",
                "................",
                "................",
                "................",
                "..OOOO....OOOO..",
                "..OHHO....OHHO..",
                "..ODLOO..OOLDO..",
                ".ODHLDO..ODLHDO.",
                ".ODDDDD..ODDDDO.",
                ".OSSSSO..OSSSSO.",
                ".OOOOOO..OOOOOO.",
                "................",
                "................",
                "................",
                "................",
                "................",
            ],
            shoes_pal,
        ),
    )


def generate_models_and_equipment() -> None:
    # Standard 1.21.10 item definitions & generated item models
    for name in ("bruzzler", "atze_red_shirt", "atze_wig", "atze_pants", "atze_shoes"):
        write_json(
            ASSETS / f"items/{name}.json",
            {"model": {"type": "minecraft:model", "model": f"{MOD_ID}:item/{name}"}},
        )
        write_json(
            ASSETS / f"models/item/{name}.json",
            {
                "parent": "minecraft:item/generated",
                "textures": {"layer0": f"{MOD_ID}:item/{name}"},
            },
        )

    # 1.21.10 equipment asset definitions (humanoid for chest/head/feet, humanoid_leggings for legs)
    for equip_id in ("atze_red_shirt", "atze_wig", "atze_shoes"):
        write_json(
            ASSETS / f"equipment/{equip_id}.json",
            {
                "layers": {
                    "humanoid": [
                        {"texture": f"{MOD_ID}:{equip_id}"}
                    ]
                }
            },
        )
    write_json(
        ASSETS / "equipment/atze_pants.json",
        {
            "layers": {
                "humanoid_leggings": [
                    {"texture": f"{MOD_ID}:atze_pants"}
                ]
            }
        },
    )


def main() -> None:
    SRC_DIR.mkdir(parents=True, exist_ok=True)
    draft_skin_path = SRC_DIR / "atze_schroeder_skin_draft.png"
    override_skin_path = SRC_DIR / "atze_schroeder_skin.png"
    runtime_skin_path = ASSETS / "textures/entity/atze_schroeder.png"

    skin_rows = build_atze_skin()
    write_png(draft_skin_path, skin_rows)

    runtime_skin_path.parent.mkdir(parents=True, exist_ok=True)
    if override_skin_path.exists():
        shutil.copy2(override_skin_path, runtime_skin_path)
    else:
        shutil.copy2(draft_skin_path, runtime_skin_path)

    (SRC_DIR / "README.txt").write_text(
        "Atze Schroeder Skin Draft\n"
        "=========================\n"
        "atze_schroeder_skin_draft.png is a procedurally generated 64x64 Minecraft skin draft.\n"
        "To replace it with your own edited skin:\n"
        "1. Open atze_schroeder_skin_draft.png in a skin editor (e.g. Blockbench, PlanetMinecraft, Skindex).\n"
        "2. Save your finished 64x64 skin here as 'atze_schroeder_skin.png'.\n"
        "3. Run: python3 scripts/generate_atze_assets.py\n"
        "(Or overwrite src/main/resources/assets/hurens0hn-additions/textures/entity/atze_schroeder.png directly.)\n",
        encoding="utf-8",
    )

    write_png(ASSETS / "textures/entity/equipment/humanoid/atze_red_shirt.png", build_shirt_equipment())
    write_png(ASSETS / "textures/entity/equipment/humanoid/atze_wig.png", build_wig_equipment())
    write_png(ASSETS / "textures/entity/equipment/humanoid_leggings/atze_pants.png", build_pants_equipment())
    write_png(ASSETS / "textures/entity/equipment/humanoid/atze_shoes.png", build_shoes_equipment())
    generate_item_textures()
    generate_models_and_equipment()
    print(f"Generated Atze assets in {ASSETS} and draft skin in {draft_skin_path}")


if __name__ == "__main__":
    main()

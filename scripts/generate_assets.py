#!/usr/bin/env python3
"""Generate placeholder pixel-art PNG textures, 1.21.10 item assets, models, and lang files for hurens0hn-additions."""

from __future__ import annotations

import json
import os
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources"
MOD_ID = "hurens0hn-additions"
ASSETS = RES / "assets" / MOD_ID


def encode_png(width: int, height: int, rgba_rows: list[list[tuple[int, int, int, int]]]) -> bytes:
    raw = bytearray()
    for y in range(height):
        raw.append(0)  # filter type 0
        for x in range(width):
            r, g, b, a = rgba_rows[y][x]
            raw.extend((r & 0xFF, g & 0xFF, b & 0xFF, a & 0xFF))

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), 9)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


def parse_hex(c: str) -> tuple[int, int, int, int]:
    c = c.lstrip("#")
    if len(c) == 6:
        return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), 255)
    if len(c) == 8:
        return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), int(c[6:8], 16))
    raise ValueError(c)


def grid_to_png(grid: list[str], palette: dict[str, tuple[int, int, int, int]]) -> bytes:
    h = len(grid)
    w = len(grid[0])
    rows = []
    for line in grid:
        assert len(line) == w, f"Row width mismatch: {len(line)} != {w}"
        rows.append([palette[ch] for ch in line])
    return encode_png(w, h, rows)


def write_bytes(path: Path, data: bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


def write_json(path: Path, obj: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


T = (0, 0, 0, 0)


def generate_textures() -> None:
    # Grayscale/white palettes for strain-tinted textures
    gray_pal = {
        ".": T,
        "O": (70, 70, 70, 255),
        "D": (135, 135, 135, 255),
        "M": (195, 195, 195, 255),
        "L": (235, 235, 235, 255),
        "W": (255, 255, 255, 255),
    }

    # 1. weed_seed.png (teardrop striped seed)
    write_bytes(
        ASSETS / "textures/item/weed_seed.png",
        grid_to_png(
            [
                "................",
                ".......OO.......",
                "......OLLD......",
                ".....OLWMMD.....",
                "....OLWMMDDD....",
                "....OLMMDDDD....",
                "...OMMMDDODMD...",
                "...OMMDODDMDD...",
                "...OMDDDOMDDD...",
                "....ODDDMDDD....",
                "....ODDDDDDO....",
                ".....ODDDDO.....",
                "......OOOO......",
                "................",
                "................",
                "................",
            ],
            gray_pal,
        ),
    )

    # 2. fresh_bud.png (fluffy leafy bud)
    write_bytes(
        ASSETS / "textures/item/fresh_bud.png",
        grid_to_png(
            [
                "................",
                "......OOOO......",
                ".....OLWWMO.....",
                "....OLWWMMMO....",
                "...OOWWMMMDMO...",
                "..OLWMMMDDDMMO..",
                "..OMMMDDDDDMMO..",
                "..OMDDDDWDDDDMO.",
                "...ODDWWDDDDDO..",
                "...OMDDDWDDMDO..",
                "....OMDDDDDMO...",
                "....OODDDDDOO...",
                "......OODDO.....",
                ".......OO.......",
                ".......OO.......",
                "................",
            ],
            gray_pal,
        ),
    )

    # 3. dried_bud.png (cured nugget with bright crystal trichomes)
    write_bytes(
        ASSETS / "textures/item/dried_bud.png",
        grid_to_png(
            [
                "................",
                "......OOO.......",
                ".....OMWMO......",
                "....ODMWMMO.....",
                "....OMDDWMO.....",
                "...ODWDDDDMO....",
                "...OMDDWDDMO....",
                "...ODDMWDDDO....",
                "....ODDWMDO.....",
                "....OMDDDO......",
                ".....ODDDO......",
                "......OOO.......",
                ".......O........",
                "................",
                "................",
                "................",
            ],
            gray_pal,
        ),
    )

    # 4. ground_weed.png (pile of flaky ground herb)
    write_bytes(
        ASSETS / "textures/item/ground_weed.png",
        grid_to_png(
            [
                "................",
                "................",
                "................",
                "................",
                "......OOOO......",
                ".....OMWWMO.....",
                "....OLWMMWMO....",
                "...OMMWMMMDDMO..",
                "..OLWMMDDDDMMO..",
                "..OMMDDDDMWDDO..",
                ".OOMDDDDDDDDMOO.",
                ".ODDDDDDDDDDDDO.",
                "..OOOOOOOOOOOO..",
                "................",
                "................",
                "................",
            ],
            gray_pal,
        ),
    )

    # 5. rolling_paper.png
    paper_pal = {
        ".": T,
        "O": parse_hex("#A09A90"),
        "P": parse_hex("#F7F3E8"),
        "S": parse_hex("#DFD8C8"),
        "G": parse_hex("#C9DFEE"),  # gum strip
    }
    write_bytes(
        ASSETS / "textures/item/rolling_paper.png",
        grid_to_png(
            [
                "................",
                "................",
                "................",
                "..OOOOOOOOOOOO..",
                ".OGGGGGGGGGGGGO.",
                ".OPPPPPPPPPPPPO.",
                ".OPPPPPPPPPPPPO.",
                ".OPPPSSPPPPPPPO.",
                ".OPPPPPSSPPPPPO.",
                ".OPPPPPPPPPSSPO.",
                ".OSSSSSSSSSSSSO.",
                "..OOOOOOOOOOOO..",
                "................",
                "................",
                "................",
                "................",
            ],
            paper_pal,
        ),
    )

    # 6. joint.png (layer0 = paper & filter, layer1 = strain-tinted tip)
    joint_body_pal = {
        ".": T,
        "O": parse_hex("#7A6F63"),
        "C": parse_hex("#D9B382"),  # cardboard crutch
        "P": parse_hex("#F5F2EB"),
        "S": parse_hex("#DFD9CE"),
    }
    write_bytes(
        ASSETS / "textures/item/joint_body.png",
        grid_to_png(
            [
                "................",
                "................",
                "................",
                "................",
                "..........OO....",
                ".........OPPO...",
                "........OPPSO...",
                ".......OPPSO....",
                "......OPPSO.....",
                ".....OCPSO......",
                "....OCCSO.......",
                "...OCCCO........",
                "...OOOO.........",
                "................",
                "................",
                "................",
            ],
            joint_body_pal,
        ),
    )
    write_bytes(
        ASSETS / "textures/item/joint_tip.png",
        grid_to_png(
            [
                "................",
                "................",
                "............OO..",
                "...........OWWO.",
                "..........OLMWO.",
                "...........OMO..",
                "............O...",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
            ],
            gray_pal,
        ),
    )

    # 7. grinder.png (round metallic herb grinder)
    grinder_pal = {
        ".": T,
        "O": parse_hex("#2A2F36"),
        "D": parse_hex("#555E6B"),
        "M": parse_hex("#8D99AE"),
        "L": parse_hex("#CBD5E1"),
        "G": parse_hex("#52B788"),
    }
    write_bytes(
        ASSETS / "textures/item/grinder.png",
        grid_to_png(
            [
                "................",
                ".....OOOOOO.....",
                "...OOLLLLLLOO...",
                "..OLLMMMMMMLLO..",
                "..OMMMGGGGMMMO..",
                ".OMMMGGGGGGMMMO.",
                ".OMMGGGGGGGGMMO.",
                ".OMDDDDDDDDDDMO.",
                ".ODDDDDDDDDDDDO.",
                ".OMDDDDDDDDDDMO.",
                ".ODDDDDDDDDDDDO.",
                "..ODDDDDDDDDDO..",
                "..OODDDDDDDDOO..",
                "...OOODDDDOOO...",
                ".....OOOOOO.....",
                "................",
            ],
            grinder_pal,
        ),
    )

    # 8. pipe.png & pipe_packed.png
    pipe_pal = {
        ".": T,
        "O": parse_hex("#3B2314"),
        "W": parse_hex("#8C5430"),
        "L": parse_hex("#B97A4B"),
        "D": parse_hex("#5E381F"),
        "B": parse_hex("#4EC94E"),
        "H": parse_hex("#8CF07D"),
    }
    write_bytes(
        ASSETS / "textures/item/pipe.png",
        grid_to_png(
            [
                "................",
                "................",
                "................",
                "................",
                "............OO..",
                "...........OLWO.",
                "....OOO...OWWO..",
                "...ODDDWOOWWO...",
                "...OWWWWLLWO....",
                "...OWWWWWWO.....",
                "....ODDDDO......",
                ".....OOOO.......",
                "................",
                "................",
                "................",
                "................",
            ],
            pipe_pal,
        ),
    )
    write_bytes(
        ASSETS / "textures/item/pipe_packed.png",
        grid_to_png(
            [
                "................",
                "................",
                "................",
                "................",
                "............OO..",
                "....BBB....OLWO.",
                "...OHBBO..OWWO..",
                "...ODDDWOOWWO...",
                "...OWWWWLLWO....",
                "...OWWWWWWO.....",
                "....ODDDDO......",
                ".....OOOO.......",
                "................",
                "................",
                "................",
                "................",
            ],
            pipe_pal,
        ),
    )

    # 9. bong.png & bong_packed.png
    bong_pal = {
        ".": T,
        "O": parse_hex("#1D4E5E"),
        "G": parse_hex("#8CE4F7"),
        "L": parse_hex("#D2F7FF"),
        "W": parse_hex("#2E86DE"),
        "B": parse_hex("#4EC94E"),
        "H": parse_hex("#A2F58E"),
        "S": parse_hex("#7F8C8D"),
    }
    write_bytes(
        ASSETS / "textures/item/bong.png",
        grid_to_png(
            [
                "......OOOO......",
                ".....OGLLGO.....",
                "......OGGO......",
                "......OGGO......",
                "......OGGO......",
                "......OGGO......",
                "......OGGO.OO...",
                ".....OGLGGOSSO..",
                "....OGLLLGSSO...",
                "...OGGWWWWGGO...",
                "...OGWWWWWWGO...",
                "...OGWWWWWWGO...",
                "....OGWWWWGO....",
                ".....OOOOOO.....",
                "................",
                "................",
            ],
            bong_pal,
        ),
    )
    write_bytes(
        ASSETS / "textures/item/bong_packed.png",
        grid_to_png(
            [
                "......OOOO......",
                ".....OGLLGO.....",
                "......OGGO......",
                "......OGGO......",
                "......OGGO..BB..",
                "......OGGO.OHHO.",
                "......OGGO.OBO..",
                ".....OGLGGOSSO..",
                "....OGLLLGSSO...",
                "...OGGWWWWGGO...",
                "...OGWWWWWWGO...",
                "...OGWWWWWWGO...",
                "....OGWWWWGO....",
                ".....OOOOOO.....",
                "................",
                "................",
            ],
            bong_pal,
        ),
    )

    # 10. strain_journal.png
    journal_pal = {
        ".": T,
        "O": parse_hex("#2D1E12"),
        "C": parse_hex("#2B6E44"),
        "L": parse_hex("#419D62"),
        "G": parse_hex("#F4D35E"),
        "P": parse_hex("#F7F3E3"),
    }
    write_bytes(
        ASSETS / "textures/item/strain_journal.png",
        grid_to_png(
            [
                "................",
                "...OOOOOOOOO....",
                "..OCLLLLLLLLOO..",
                "..OCLLGGGLLLOPO.",
                "..OCLGLLLGLLOPO.",
                "..OCLLGGGLLLOPO.",
                "..OCLLLGLLLLOPO.",
                "..OCLGGGGLLLOPO.",
                "..OCLLLGLLLLOPO.",
                "..OCLLLLLLLLOPO.",
                "..OCLLLLLLLLOPO.",
                "..OCCCCCLLLCCPO.",
                "...OOOOOOOOOOO..",
                "................",
                "................",
                "................",
            ],
            journal_pal,
        ),
    )

    # 11. Crop stage textures (0..4) - white/grayscale leaf pixels so tintindex=0 colors them cleanly
    crop_stages = [
        # Stage 0: tiny sprout
        [
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "......O..O......",
            ".....OL..LO.....",
            "......OWWO......",
            ".......OO.......",
            ".......OO.......",
            ".......OO.......",
        ],
        # Stage 1: small seedling
        [
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            ".......OO.......",
            ".....OOMMOO.....",
            "....OLLWWLLO....",
            ".....OOMMOO.....",
            ".......OO.......",
            "....OOMMMOO.....",
            ".....OOWOO......",
            ".......OO.......",
            ".......OO.......",
            ".......OO.......",
        ],
        # Stage 2: medium leafy bush
        [
            "................",
            "................",
            ".......OO.......",
            "......OMMO......",
            "....OOOWWOOO....",
            "...OLLWWWWLLO...",
            "....OOOMMOOO....",
            "..OOOMMMMMMOOO..",
            ".OLLWWMMMMWWLLO.",
            "..OOOOMMMMOOOO..",
            "....OOMMMMOO....",
            "...OOMMMMMMOO...",
            "......OMMO......",
            ".......OO.......",
            ".......OO.......",
            ".......OO.......",
        ],
        # Stage 3: tall branching plant
        [
            "......OOOO......",
            ".....OLWWLO.....",
            "....OLWWWWLO....",
            "..OOOMMMMMMOOO..",
            ".OLLWWMMMMWWLLO.",
            "..OOOOMMMMOOOO..",
            "...OOMWWWWMMOO..",
            ".OOOMMWWWWMMOOO.",
            "OLLWWMMMMMMWWLLO",
            ".OOOOMMMMMMOOOO.",
            "...OOMMMMMMOO...",
            "..OOOMMMMMMOOO..",
            ".....OOMMOO.....",
            "......OMMO......",
            ".......OO.......",
            ".......OO.......",
        ],
        # Stage 4: mature flowering plant with frosty top colas
        [
            "......OWWO......",
            ".....OWWWWO.....",
            "....OWWWWWWO....",
            "..OOOWWWWWWO0O..".replace("0", "O"),
            ".OLWWWWWWWWWWLO.",
            ".OOMMWWWWWWMOMO.",
            ".OOOMMWWWWMMMOO.",
            "OOWWWMMMMMMWWWOO",
            "OLWWWWMMMMWWWWLO",
            ".OOMMMMMMMMMMOO.",
            "..OOMMWWWWMMOO..",
            ".OOOMMWWWWMMOOO.",
            "....OOMMMMOO....",
            "......OMMO......",
            ".......OO.......",
            ".......OO.......",
        ],
    ]
    for idx, grid in enumerate(crop_stages):
        write_bytes(ASSETS / f"textures/block/weed_crop_stage_{idx}.png", grid_to_png(grid, gray_pal))

    # 12. Drying rack wood texture
    wood_pal = {
        "A": parse_hex("#8F6239"),
        "B": parse_hex("#A67749"),
        "C": parse_hex("#6E4826"),
        "D": parse_hex("#523418"),
    }
    wood_grid = []
    for y in range(16):
        row = []
        for x in range(16):
            if y % 4 == 0:
                row.append("C")
            elif (x + y) % 5 == 0:
                row.append("B")
            elif (x * 3 + y) % 7 == 0:
                row.append("D")
            else:
                row.append("A")
        wood_grid.append("".join(row))
    write_bytes(ASSETS / "textures/block/drying_rack_wood.png", grid_to_png(wood_grid, wood_pal))

    # 13. Breeding table textures (top, side, bottom)
    bt_pal = {
        "D": parse_hex("#4A2F1B"),
        "W": parse_hex("#7C5232"),
        "L": parse_hex("#9E6D45"),
        "S": parse_hex("#3A2514"),
        "G": parse_hex("#45B85A"),
        "H": parse_hex("#7CEB8B"),
        "P": parse_hex("#A855F7"),
        "Q": parse_hex("#D8B4FE"),
    }
    write_bytes(
        ASSETS / "textures/block/breeding_table_top.png",
        grid_to_png(
            [
                "DDDDDDDDDDDDDDDD",
                "DLLLLLLLLLLLLLLD",
                "DLWWWWWWWWWWWWLD",
                "DLWGGGGWWPPPPWLD",
                "DLWGHHGWWPQQPWLD",
                "DLWGHHGWWPQQPWLD",
                "DLWGGGGWWPPPPWLD",
                "DLWWWWWWWWWWWWLD",
                "DLWWWWWWWWWWWWLD",
                "DLWWGGWWWWPPWWLD",
                "DLWGHHGWWPQQPWLD",
                "DLWWGGWWWWPPWWLD",
                "DLWWWWWWWWWWWWLD",
                "DLWWWWWWWWWWWWLD",
                "DLLLLLLLLLLLLLLD",
                "DDDDDDDDDDDDDDDD",
            ],
            bt_pal,
        ),
    )
    write_bytes(
        ASSETS / "textures/block/breeding_table_side.png",
        grid_to_png(
            [
                "DDDDDDDDDDDDDDDD",
                "LLLLLLLLLLLLLLLL",
                "DDDDDDDDDDDDDDDD",
                "DWWWDWWGGWWDWWWD",
                "DWWWDWGHHGWDWWWD",
                "DWWWDWWGGWWDWWWD",
                "DWWWDWWWWWWDWWWD",
                "DWWDDDDDDDDDDWWD",
                "DWWWWWWWWWWWWWWD",
                "DWWPWWWWWWWWPWWD",
                "DWWPQWWWWWWQPWWD",
                "DWWWWWWWWWWWWWWD",
                "DSSSSSSSSSSSSSSD",
                "DWWWWWWWWWWWWWWD",
                "DDDDDDDDDDDDDDDD",
                "SSSSSSSSSSSSSSSS",
            ],
            bt_pal,
        ),
    )
    write_bytes(
        ASSETS / "textures/block/breeding_table_bottom.png",
        grid_to_png(wood_grid, wood_pal),
    )

    # 14. Mod icon (16x16 scaled 2x -> 32x32 green stylized leaf badge)
    icon_pal = {
        ".": parse_hex("#14261C"),
        "B": parse_hex("#224431"),
        "D": parse_hex("#2D7A47"),
        "G": parse_hex("#4CC96E"),
        "H": parse_hex("#95F5A8"),
        "Y": parse_hex("#F4D35E"),
    }
    small_icon = [
        "................",
        ".BBBBBBBBBBBBBB.",
        ".B.....GG.....B.",
        ".B....GHHG....B.",
        ".B...DGHHGD...B.",
        ".B.GG.DGHD.GG.B.",
        ".BGHGDGGGGDGHGB.",
        ".B.DGGGGGGGGD.B.",
        ".B.GGGGYYGGGG.B.",
        ".BGGGGGGGGGGGGB.",
        ".B..DDGGGGDD..B.",
        ".B.....GG.....B.",
        ".B.....DD.....B.",
        ".B.....DD.....B.",
        ".BBBBBBBBBBBBBB.",
        "................",
    ]
    rows32 = []
    for line in small_icon:
        row = []
        for ch in line:
            px = icon_pal[ch]
            row.extend([px, px])
        rows32.append(row)
        rows32.append(list(row))
    write_bytes(ASSETS / "icon.png", encode_png(32, 32, rows32))


def generate_models_and_items() -> None:
    # Helper for 1.21.10 item asset JSON
    def simple_item(name: str, tinted: bool = False) -> None:
        model_obj: dict[str, object] = {
            "type": "minecraft:model",
            "model": f"{MOD_ID}:item/{name}",
        }
        if tinted:
            model_obj["tints"] = [
                {
                    "type": "minecraft:custom_model_data",
                    "index": 0,
                    "default": 0xFFFFFF,
                }
            ]
        write_json(ASSETS / f"items/{name}.json", {"model": model_obj})
        write_json(
            ASSETS / f"models/item/{name}.json",
            {
                "parent": "minecraft:item/generated",
                "textures": {"layer0": f"{MOD_ID}:item/{name}"},
            },
        )

    for name in ("weed_seed", "fresh_bud", "dried_bud", "ground_weed"):
        simple_item(name, tinted=True)

    for name in (
        "rolling_paper",
        "grinder",
        "pipe",
        "pipe_packed",
        "bong",
        "bong_packed",
        "strain_journal",
    ):
        simple_item(name, tinted=False)

    # Joint: layer0 = untinted body, layer1 = strain-tinted tip
    write_json(
        ASSETS / "items/joint.json",
        {
            "model": {
                "type": "minecraft:model",
                "model": f"{MOD_ID}:item/joint",
                "tints": [
                    {"type": "minecraft:constant", "value": 0xFFFFFF},
                    {
                        "type": "minecraft:custom_model_data",
                        "index": 0,
                        "default": 0xFFFFFF,
                    },
                ],
            }
        },
    )
    write_json(
        ASSETS / "models/item/joint.json",
        {
            "parent": "minecraft:item/generated",
            "textures": {
                "layer0": f"{MOD_ID}:item/joint_body",
                "layer1": f"{MOD_ID}:item/joint_tip",
            },
        },
    )

    # Block items
    write_json(
        ASSETS / "items/drying_rack.json",
        {"model": {"type": "minecraft:model", "model": f"{MOD_ID}:block/drying_rack"}},
    )
    write_json(
        ASSETS / "items/breeding_table.json",
        {"model": {"type": "minecraft:model", "model": f"{MOD_ID}:block/breeding_table"}},
    )

    # Block models: weed_crop_stage_0..4 with explicit crossed quads and tintindex 0
    for stage in range(5):
        tex = f"{MOD_ID}:block/weed_crop_stage_{stage}"
        write_json(
            ASSETS / f"models/block/weed_crop_stage_{stage}.json",
            {
                "ambientocclusion": False,
                "textures": {"cross": tex, "particle": tex},
                "elements": [
                    {
                        "from": [0.8, 0, 8],
                        "to": [15.2, 16, 8],
                        "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True},
                        "shade": False,
                        "faces": {
                            "north": {"uv": [0, 0, 16, 16], "texture": "#cross", "tintindex": 0},
                            "south": {"uv": [0, 0, 16, 16], "texture": "#cross", "tintindex": 0},
                        },
                    },
                    {
                        "from": [8, 0, 0.8],
                        "to": [8, 16, 15.2],
                        "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True},
                        "shade": False,
                        "faces": {
                            "west": {"uv": [0, 0, 16, 16], "texture": "#cross", "tintindex": 0},
                            "east": {"uv": [0, 0, 16, 16], "texture": "#cross", "tintindex": 0},
                        },
                    },
                ],
            },
        )

    # Block model: drying_rack (wooden frame with two posts and top crossbar)
    write_json(
        ASSETS / "models/block/drying_rack.json",
        {
            "parent": "minecraft:block/block",
            "textures": {
                "wood": f"{MOD_ID}:block/drying_rack_wood",
                "particle": f"{MOD_ID}:block/drying_rack_wood",
            },
            "elements": [
                # Left post
                {
                    "from": [1, 0, 7],
                    "to": [3, 15, 9],
                    "faces": {k: {"texture": "#wood"} for k in ("north", "east", "south", "west", "up", "down")},
                },
                # Right post
                {
                    "from": [13, 0, 7],
                    "to": [15, 15, 9],
                    "faces": {k: {"texture": "#wood"} for k in ("north", "east", "south", "west", "up", "down")},
                },
                # Top crossbar
                {
                    "from": [0, 13, 6.5],
                    "to": [16, 15.5, 9.5],
                    "faces": {k: {"texture": "#wood"} for k in ("north", "east", "south", "west", "up", "down")},
                },
                # Left foot
                {
                    "from": [0.5, 0, 4],
                    "to": [3.5, 1.5, 12],
                    "faces": {k: {"texture": "#wood"} for k in ("north", "east", "south", "west", "up", "down")},
                },
                # Right foot
                {
                    "from": [12.5, 0, 4],
                    "to": [15.5, 1.5, 12],
                    "faces": {k: {"texture": "#wood"} for k in ("north", "east", "south", "west", "up", "down")},
                },
            ],
        },
    )

    # Block model: breeding_table
    write_json(
        ASSETS / "models/block/breeding_table.json",
        {
            "parent": "minecraft:block/cube_bottom_top",
            "textures": {
                "top": f"{MOD_ID}:block/breeding_table_top",
                "side": f"{MOD_ID}:block/breeding_table_side",
                "bottom": f"{MOD_ID}:block/breeding_table_bottom",
            },
        },
    )

    # Lang file
    write_json(
        ASSETS / "lang/en_us.json",
        {
            f"itemGroup.{MOD_ID}.main": "hurens0hn-additions",
            f"item.{MOD_ID}.weed_seed": "Herb Seeds",
            f"item.{MOD_ID}.fresh_bud": "Fresh Bud",
            f"item.{MOD_ID}.dried_bud": "Dried Bud",
            f"item.{MOD_ID}.ground_weed": "Ground Herb",
            f"item.{MOD_ID}.rolling_paper": "Rolling Paper",
            f"item.{MOD_ID}.joint": "Rolled Joint",
            f"item.{MOD_ID}.grinder": "Herb Grinder",
            f"item.{MOD_ID}.pipe": "Wooden Pipe",
            f"item.{MOD_ID}.bong": "Glass Bong",
            f"item.{MOD_ID}.strain_journal": "Strain Journal",
            f"item.{MOD_ID}.drying_rack": "Drying Rack",
            f"item.{MOD_ID}.breeding_table": "Breeding Table",
            f"block.{MOD_ID}.weed_crop": "Herb Plant",
            f"block.{MOD_ID}.drying_rack": "Drying Rack",
            f"block.{MOD_ID}.breeding_table": "Breeding Table",
        },
    )


def main() -> None:
    generate_textures()
    generate_models_and_items()
    print(f"Generated {MOD_ID} assets under {ASSETS}")


if __name__ == "__main__":
    main()

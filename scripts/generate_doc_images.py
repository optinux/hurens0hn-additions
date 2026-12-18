#!/usr/bin/env python3
"""
Generate documentation item, block, catalyst, and crafting recipe images in docs/images/
matching the existing Minecraft GUI style used across README.md.
"""

from __future__ import annotations

import zipfile
import io
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "hurens0hn-additions"
DOCS_IMG = ROOT / "docs" / "images"


def find_mc_jar() -> Path:
    candidates = sorted((ROOT / ".gradle" / "loom-cache" / "minecraftMaven").rglob("minecraft-merged-*.jar"))
    if not candidates:
        raise FileNotFoundError("Could not locate minecraft-merged-*.jar under .gradle/loom-cache")
    return candidates[0]


def load_mc_texture(zf: zipfile.ZipFile, rel_path: str) -> Image.Image:
    data = zf.read(f"assets/minecraft/textures/{rel_path}")
    return Image.open(io.BytesIO(data)).convert("RGBA")


def load_mod_texture(rel_path: str) -> Image.Image:
    return Image.open(ASSETS / "textures" / rel_path).convert("RGBA")


def save_nearest(img: Image.Image, out_path: Path, size: tuple[int, int]) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    resized = img.resize(size, Image.Resampling.NEAREST)
    resized.save(out_path)


def render_telefonanschluss_preview() -> Image.Image:
    """Render a crisp 96x96 3D isometric-style preview of the 1&1 Telefonanschluss faceplate."""
    front = load_mod_texture("block/telefonanschluss_front.png")
    side = load_mod_texture("block/telefonanschluss_side.png")

    canvas = Image.new("RGBA", (96, 96), (0, 0, 0, 0))
    # Draw subtle 3D stepped faceplate box centered nicely at 96x96
    side_dark = side.copy()
    side_px = side_dark.load()
    for y in range(side_dark.height):
        for x in range(side_dark.width):
            r, g, b, a = side_px[x, y]
            if a > 0:
                side_px[x, y] = (int(r * 0.72), int(g * 0.72), int(b * 0.72), a)

    side_bottom = side.copy()
    bot_px = side_bottom.load()
    for y in range(side_bottom.height):
        for x in range(side_bottom.width):
            r, g, b, a = bot_px[x, y]
            if a > 0:
                bot_px[x, y] = (int(r * 0.56), int(g * 0.56), int(b * 0.56), a)

    draw = ImageDraw.Draw(canvas)
    # Isometric wall-socket box: top-left (22, 16) size 56x56 + extruded right/bottom edges
    face = front.resize((56, 56), Image.Resampling.NEAREST)
    dx, dy = 10, 10
    # Right side depth strip
    for step in range(dx):
        strip = side_dark.resize((1, 56), Image.Resampling.NEAREST)
        canvas.paste(strip, (22 + 56 + step, 16 + step), strip)
    # Bottom depth strip
    for step in range(dy):
        strip = side_bottom.resize((56, 1), Image.Resampling.NEAREST)
        canvas.paste(strip, (22 + step, 16 + 56 + step), strip)
    # Front face on top
    canvas.paste(face, (22, 16), face)
    # Clean 1px subtle border highlight around front face
    draw.rectangle([21, 15, 78, 72], outline=(76, 74, 70, 255))
    return canvas


def blank_recipe_template() -> Image.Image:
    tpl = Image.open(DOCS_IMG / "recipes" / "grinder.png").convert("RGBA")
    draw = ImageDraw.Draw(tpl)
    slot_bg = (139, 139, 139, 255)
    # Clear 3x3 input slots ([27..74], [81..128], [135..182])
    for row in range(3):
        for col in range(3):
            x0 = 27 + col * 54
            y0 = 27 + row * 54
            draw.rectangle([x0, y0, x0 + 47, y0 + 47], fill=slot_bg)
    # Clear output slot [297..368, 69..140]
    draw.rectangle([297, 69, 368, 140], fill=slot_bg)
    return tpl


def make_recipe(grid: list[Image.Image | None], output: Image.Image) -> Image.Image:
    canvas = blank_recipe_template()
    for idx, tex in enumerate(grid):
        if tex is None:
            continue
        row, col = divmod(idx, 3)
        x0 = 27 + col * 54
        y0 = 27 + row * 54
        icon = tex.resize((44, 44), Image.Resampling.NEAREST)
        canvas.paste(icon, (x0 + 2, y0 + 2), icon)

    out_icon = output.resize((52, 52), Image.Resampling.NEAREST)
    canvas.paste(out_icon, (297 + 10, 69 + 10), out_icon)
    return canvas


def main() -> None:
    mc_jar = find_mc_jar()
    with zipfile.ZipFile(mc_jar) as zf:
        iron = load_mc_texture(zf, "item/iron_ingot.png")
        copper = load_mc_texture(zf, "item/copper_ingot.png")
        redstone = load_mc_texture(zf, "item/redstone.png")
        note_block = load_mc_texture(zf, "block/note_block.png")

    bruzzler = load_mod_texture("item/bruzzler.png")
    shirt = load_mod_texture("item/atze_red_shirt.png")
    wig = load_mod_texture("item/atze_wig.png")
    pants = load_mod_texture("item/atze_pants.png")
    shoes = load_mod_texture("item/atze_shoes.png")
    phone = load_mod_texture("item/kundenakquise.png")
    deluxe_phone = load_mod_texture("item/kundenakquise_deluxe.png")
    joint = Image.open(DOCS_IMG / "items" / "joint.png").convert("RGBA")
    telefon_block = render_telefonanschluss_preview()

    # Items (64x64)
    for name, img in [
        ("bruzzler", bruzzler),
        ("atze_red_shirt", shirt),
        ("atze_wig", wig),
        ("atze_pants", pants),
        ("atze_shoes", shoes),
        ("kundenakquise", phone),
        ("kundenakquise_deluxe", deluxe_phone),
    ]:
        save_nearest(img, DOCS_IMG / "items" / f"{name}.png", (64, 64))

    # Block (96x96)
    DOCS_IMG.joinpath("blocks").mkdir(parents=True, exist_ok=True)
    telefon_block.save(DOCS_IMG / "blocks" / "telefonanschluss.png")

    # Catalysts (48x48)
    save_nearest(bruzzler, DOCS_IMG / "catalysts" / "bruzzler.png", (48, 48))
    telefon_block.resize((48, 48), Image.Resampling.BILINEAR).save(DOCS_IMG / "catalysts" / "telefonanschluss.png")
    save_nearest(phone, DOCS_IMG / "catalysts" / "kundenakquise.png", (48, 48))

    # Crafting recipes (396x210)
    telefon_recipe = make_recipe(
        [
            None, iron, None,
            copper, redstone, note_block,
            None, redstone, None,
        ],
        telefon_block.resize((32, 32), Image.Resampling.NEAREST),
    )
    (DOCS_IMG / "recipes").mkdir(parents=True, exist_ok=True)
    telefon_recipe.save(DOCS_IMG / "recipes" / "telefonanschluss.png")

    # Infused Kundenakquise recipe card with glowing purple overlay on output phone
    infused_out = phone.resize((32, 32), Image.Resampling.NEAREST).copy()
    px = infused_out.load()
    for y in range(infused_out.height):
        for x in range(infused_out.width):
            r, g, b, a = px[x, y]
            if a > 0:
                px[x, y] = (min(255, int(r * 0.8 + 55)), int(g * 0.75 + 20), min(255, int(b * 0.9 + 50)), a)

    infusion_recipe = make_recipe(
        [
            phone, joint, None,
            None, None, None,
            None, None, None,
        ],
        infused_out,
    )
    infusion_recipe.save(DOCS_IMG / "recipes" / "phone_infusion.png")

    print("Generated all new documentation images under", DOCS_IMG)


if __name__ == "__main__":
    main()

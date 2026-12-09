"""Writes the hopper module looks into the bundled resource pack.

Usage: python3 -I tools/hopper_modules.py <Minecraft 26.4 client JAR>

A module is a banner pattern with its pattern taken away (see HopperModule). The pack replaces the item model
definitions of the two pattern kinds the modules use with a choice on the item's custom model data string: a
module shows its own icon, and every other item of that kind falls back to vanilla's own model, read from the
client JAR. A client without the pack draws the plain banner pattern, never the missing texture.

The two icons are drawn here, pixel by pixel, for this mod: a paper card with a gold funnel and a redstone arrow
pointing up (the pull module), and a gold frame strung with a string mesh around a redstone dot (the filter).
"""
import json
import sys
import zipfile
from pathlib import Path

from PIL import Image

PROJECT = Path(__file__).resolve().parent.parent
PACK = PROJECT / "src/main/resources/resourcepacks/vanilla_plus_features/assets"
NAMESPACE = "vanilla_plus_features"
MODULES = {
    "pull_module": "globe_banner_pattern",
    "filter_module": "bordure_indented_banner_pattern",
}

PAPER = (0xE9, 0xE4, 0xD4)
PAPER_SHADE = (0xC9, 0xC2, 0xAC)
OUTLINE = (0x3B, 0x33, 0x2A)
GOLD = (0xF2, 0xC6, 0x3A)
GOLD_SHADE = (0xB8, 0x86, 0x1E)
REDSTONE = (0xD4, 0x1E, 0x1E)
REDSTONE_DARK = (0x8A, 0x10, 0x10)
STRING = (0xF4, 0xF4, 0xF4)
STRING_SHADE = (0xBD, 0xBD, 0xBD)


def card(image):
    """A paper card with a dark outline, the shape both icons share."""
    for y in range(1, 15):
        for x in range(2, 14):
            edge = x in (2, 13) or y in (1, 14)
            colour = OUTLINE if edge else (PAPER_SHADE if x == 12 or y == 13 else PAPER)
            image.putpixel((x, y), colour + (255,))


def pull_icon():
    image = Image.new("RGBA", (16, 16))
    card(image)
    # A gold funnel, wide at the bottom of the card and narrow in the middle, like a hopper seen from the side.
    for row, (left, right) in enumerate([(4, 11), (5, 10), (6, 9), (7, 8)]):
        y = 12 - row
        for x in range(left, right + 1):
            colour = GOLD_SHADE if x in (left, right) else GOLD
            image.putpixel((x, y), colour + (255,))
    # A redstone arrow above it, pointing up through the card.
    for y in range(4, 9):
        image.putpixel((7, y), REDSTONE + (255,))
        image.putpixel((8, y), REDSTONE_DARK + (255,))
    for x, y in [(5, 5), (6, 4), (9, 4), (10, 5)]:
        image.putpixel((x, y), REDSTONE + (255,))
    image.putpixel((7, 3), REDSTONE + (255,))
    image.putpixel((8, 3), REDSTONE + (255,))
    return image


def filter_icon():
    image = Image.new("RGBA", (16, 16))
    card(image)
    # A gold frame.
    for y in range(3, 13):
        for x in range(4, 12):
            if x in (4, 11) or y in (3, 12):
                image.putpixel((x, y), (GOLD_SHADE if x == 11 or y == 12 else GOLD) + (255,))
    # A string mesh inside it, every other line.
    for y in range(4, 12):
        for x in range(5, 11):
            if x % 2 == 1 or y % 2 == 1:
                image.putpixel((x, y), (STRING if (x + y) % 2 else STRING_SHADE) + (255,))
    # A redstone dot in the middle: the one item allowed through.
    for x, y in [(7, 7), (8, 7), (7, 8), (8, 8)]:
        image.putpixel((x, y), (REDSTONE if (x, y) != (8, 8) else REDSTONE_DARK) + (255,))
    return image


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def main():
    client = zipfile.ZipFile(sys.argv[1])
    textures = PACK / NAMESPACE / "textures/item"
    textures.mkdir(parents=True, exist_ok=True)
    pull_icon().save(textures / "pull_module.png")
    filter_icon().save(textures / "filter_module.png")

    for module, base in MODULES.items():
        write_json(PACK / NAMESPACE / "models/item" / f"{module}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NAMESPACE}:item/{module}"}})
        vanilla = json.loads(client.read(f"assets/minecraft/items/{base}.json"))
        write_json(PACK / "minecraft/items" / f"{base}.json", {
            "model": {
                "type": "minecraft:select",
                "property": "minecraft:custom_model_data",
                "index": 0,
                "cases": [{"when": f"{NAMESPACE}:{module}",
                           "model": {"type": "minecraft:model", "model": f"{NAMESPACE}:item/{module}"}}],
                "fallback": vanilla["model"],
            }
        })


if __name__ == "__main__":
    main()

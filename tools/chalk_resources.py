"""Writes the chalk feature's generated resources: recipes, item definitions, models, lang and textures.

Usage: python3 -I tools/chalk_resources.py

Carried over from Vanilla Chalk's resource generator. The assets go into the bundled resource
pack (and from there into the mod JAR, see build.gradle) under Vanilla Chalk's own namespace, and the
recipes only load while chalk is switched on. Everything it writes is committed, so a build doesn't
need Python. Run it again after changing the colors, names or pixel art below. The textures are drawn
here from the character grids, so the artwork is all this project's own.
"""
import json
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RESOURCES = ROOT / "src/main/resources"
ASSETS = RESOURCES / "resourcepacks/vanilla_plus_features/assets/vanilla_chalk"
DATA = RESOURCES / "data/vanilla_chalk"

# Dye colors in vanilla's order, with the RGB vanilla tints sheep and leather with
# (DyeColor.getTextureDiffuseColor), which the mod uses for marks and items too.
COLORS = {
    "white": 0xF9FFFE, "orange": 0xF9801D, "magenta": 0xC74EBD, "light_blue": 0x3AB3DA,
    "yellow": 0xFED83D, "lime": 0x80C71F, "pink": 0xF38BAA, "gray": 0x474F52,
    "light_gray": 0x9D9D97, "cyan": 0x169C9C, "purple": 0x8932B8, "blue": 0x3C44AA,
    "brown": 0x835432, "green": 0x5E7C16, "red": 0xB02E26, "black": 0x1D1D21,
}
SHAPES = ["cross", "arrow", "corner_arrow"]
DURABILITY = 64
# Data pack files load only while the chalk switch is on (see FeatureSwitches).
LOAD_CONDITIONS = [{"condition": "vanilla_plus_features:feature_enabled", "feature": "chalk"}]

# Pixel art. '.' is transparent; other characters are grey levels, tinted by the chalk's color.
SHADES = {"#": 255, "+": 222, "-": 190, "o": 150}

MARK_ARROW = """
................
.......##.......
......#++#......
.....#+##+#.....
....##.##.##....
...#+..##..+#...
.......#+.......
.......##.......
.......+#.......
.......##.......
.......#+.......
.......##.......
.......#........
................
................
................
"""

MARK_CORNER_ARROW = """
................
.#####+.........
.#+#............
.##+............
.#..#...........
.+...##.........
......#+........
.......##.......
........+#......
.........##.....
..........#+....
...........##...
............#...
................
................
................
"""

MARK_CROSS = """
................
................
..##.......+#...
..+##.....##....
...#+#...##.....
....##..+#......
.....####.......
......#+........
.....#+##.......
....##..##......
...##....+#.....
..+#......##....
..#........#....
................
................
................
"""

CHALK_STICK = """
................
................
................
...........oo...
..........o##o..
.........o#+#o..
........o#+#o...
.......o#+#o....
......o#+#o.....
.....o-+#o......
....o-+-o.......
...o-+-o........
...o--o.........
....oo..........
................
................
"""

# The glow layer is drawn untinted, so it keeps its own colors whatever the dye: '*' is the pale aqua of
# glow ink and '%' a deeper teal that still shows on white and other light chalk. Three bands cross the
# stick, and every pixel sits inside its outline (glow_layer() checks this).
GLOW_SPARKLES = """
................
................
................
................
................
..........%*%...
................
........%*%.....
................
................
.....%*%........
................
................
................
................
................
"""
GLOW_COLORS = {"*": (178, 255, 235), "%": (32, 178, 170)}


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def png(path, rows):
    """A minimal RGBA PNG writer, so the script needs nothing beyond the standard library."""
    height = len(rows)
    width = len(rows[0])
    raw = b"".join(b"\x00" + b"".join(struct.pack("4B", *pixel) for pixel in row) for row in rows)

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body) & 0xFFFFFFFF)

    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def pixels(grid):
    lines = [line for line in grid.strip("\n").split("\n")]
    assert len(lines) == 16 and all(len(line) == 16 for line in lines), "grids are 16x16"
    rows = []
    for line in lines:
        row = []
        for char in line:
            if char == ".":
                row.append((0, 0, 0, 0))
            elif char in GLOW_COLORS:
                row.append(GLOW_COLORS[char] + (255,))
            else:
                grey = SHADES[char]
                row.append((grey, grey, grey, 255))
        rows.append(row)
    return rows


def glow_layer():
    """The glow sparkles, refusing any pixel off the stick or on its outline."""
    stick_lines = CHALK_STICK.strip("\n").split("\n")
    for y, line in enumerate(GLOW_SPARKLES.strip("\n").split("\n")):
        for x, char in enumerate(line):
            if char != "." and stick_lines[y][x] in ".o":
                raise ValueError(f"glow pixel at {x},{y} is outside the chalk stick")
    return pixels(GLOW_SPARKLES)


def title(color):
    return " ".join(word.capitalize() for word in color.split("_"))


def item_name(color, glow):
    chalk = "Glow Chalk" if glow else "Chalk"
    return chalk if color == "white" else f"{title(color)} {chalk}"


def item_path(color, glow):
    return f"{color}_glow_chalk" if glow else f"{color}_chalk"


def chalk_result(color, glow):
    path = item_path(color, glow)
    return {
        "id": "minecraft:flower_banner_pattern",
        "components": {
            "minecraft:item_model": f"vanilla_chalk:{path}",
            "minecraft:item_name": {"translate": f"item.vanilla_chalk.{path}", "fallback": item_name(color, glow)},
            "minecraft:max_stack_size": 1,
            "minecraft:max_damage": DURABILITY,
            "minecraft:damage": 0,
            "minecraft:custom_data": {"vanilla_chalk": {"color": color, "glow": glow}},
            "!minecraft:provides_banner_patterns": {},
        },
    }


def recipes():
    recipe_dir = DATA / "recipe"
    for old in recipe_dir.glob("*.json") if recipe_dir.exists() else []:
        old.unlink()
    for color in COLORS:
        for glow in (False, True):
            ingredients = ["minecraft:calcite", "minecraft:calcite"]
            if color != "white":
                ingredients.append(f"minecraft:{color}_dye")
            if glow:
                ingredients.append("minecraft:glow_ink_sac")
            write_json(recipe_dir / f"{item_path(color, glow)}.json", {
                "fabric:load_conditions": LOAD_CONDITIONS,
                "type": "minecraft:crafting_shapeless",
                "category": "misc",
                "group": "vanilla_chalk:glow_chalk" if glow else "vanilla_chalk:chalk",
                "ingredients": ingredients,
                "result": chalk_result(color, glow),
            })
    write_json(recipe_dir / "chalk_conversion.json", {
        "fabric:load_conditions": LOAD_CONDITIONS,
        "type": "vanilla_chalk:chalk_conversion",
    })


def models_and_items():
    write_json(ASSETS / "models/item/chalk.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "vanilla_chalk:item/chalk"},
    })
    write_json(ASSETS / "models/item/glow_chalk.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "vanilla_chalk:item/chalk", "layer1": "vanilla_chalk:item/glow_chalk_sparkles"},
    })
    for shape in SHAPES:
        texture = f"vanilla_chalk:block/mark_{shape}"
        # A single face a hair above the supporting block, unshaded so every side looks alike.
        write_json(ASSETS / f"models/mark/{shape}.json", {
            "ambientocclusion": False,
            "textures": {"particle": texture, "mark": texture},
            "elements": [{
                "from": [0, 0, 0],
                "to": [16, 0.1, 16],
                "shade": False,
                "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#mark", "tintindex": 0}},
            }],
        })
    for color, rgb in COLORS.items():
        tint = [{"type": "minecraft:constant", "value": rgb}]
        for glow in (False, True):
            write_json(ASSETS / f"items/{item_path(color, glow)}.json", {
                "model": {"type": "minecraft:model",
                          "model": "vanilla_chalk:item/glow_chalk" if glow else "vanilla_chalk:item/chalk",
                          "tints": tint},
            })
        for shape in SHAPES:
            write_json(ASSETS / f"items/mark/{color}_{shape}.json", {
                "model": {"type": "minecraft:model", "model": f"vanilla_chalk:mark/{shape}", "tints": tint},
            })


def lang():
    entries = {}
    for color in COLORS:
        for glow in (False, True):
            entries[f"item.vanilla_chalk.{item_path(color, glow)}"] = item_name(color, glow)
    write_json(ASSETS / "lang/en_us.json", entries)


def textures():
    png(ASSETS / "textures/block/mark_arrow.png", pixels(MARK_ARROW))
    png(ASSETS / "textures/block/mark_corner_arrow.png", pixels(MARK_CORNER_ARROW))
    png(ASSETS / "textures/block/mark_cross.png", pixels(MARK_CROSS))
    stick = pixels(CHALK_STICK)
    png(ASSETS / "textures/item/chalk.png", stick)
    png(ASSETS / "textures/item/glow_chalk_sparkles.png", glow_layer())


if __name__ == "__main__":
    recipes()
    models_and_items()
    lang()
    textures()
    print("Generated the chalk resources in", RESOURCES)

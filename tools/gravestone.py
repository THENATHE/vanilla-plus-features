"""Writes the gravestone look into the bundled resource pack.

Usage: python3 -I tools/gravestone.py <Minecraft 26.3 client JAR>

A grave is a mossy stone brick wall with one low arm and no post, a state vanilla never makes (see GraveBlocks).
The pack's blockstate for that wall is vanilla's own, read from the client JAR, with two changes:
- every arm part also asks that the wall isn't a grave, so the four grave states draw nothing of the wall;
- one part per direction draws the gravestone for exactly those states, low or tall, dry or waterlogged.
Every other state of the wall draws the same models as vanilla.

The gravestone model and its two textures are drawn here, pixel by pixel, for this mod.
"""
import json
import random
import sys
import zipfile
from pathlib import Path

from PIL import Image

PROJECT = Path(__file__).resolve().parent.parent
PACK = PROJECT / "src/main/resources/resourcepacks/vanilla_plus_features/assets"
NAMESPACE = "vanilla_plus_features"
WALL = "mossy_stone_brick_wall"
SIDES = ("north", "east", "south", "west")
ROTATION = {"north": 0, "east": 90, "south": 180, "west": 270}

STONE = [(0x8E, 0x8F, 0x8C), (0x84, 0x85, 0x82), (0x7A, 0x7B, 0x79), (0x96, 0x97, 0x93)]
CARVING = (0x55, 0x56, 0x55)
CARVING_LIGHT = (0xA6, 0xA7, 0xA3)
MOSS = [(0x5A, 0x6B, 0x33), (0x4B, 0x5C, 0x2A), (0x6A, 0x7A, 0x3A)]
EDGE = (0x6C, 0x6D, 0x6B)


def stone_texture():
    """Weathered stone. The front of the headstone (x 5-10, y 2-13) carries a carved cross."""
    rng = random.Random(1611)
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            colour = rng.choice(STONE)
            if (x in (0, 15) or y in (0, 15)) and rng.random() < 0.6:
                colour = EDGE
            if y >= 13 and rng.random() < 0.35:
                colour = rng.choice(MOSS)
            image.putpixel((x, y), colour + (255,))
    cross = [(7, row) for row in range(4, 12)] + [(8, row) for row in range(4, 12)]
    cross += [(column, row) for column in (6, 9) for row in (6, 7)]
    for x, y in cross:
        image.putpixel((x, y), CARVING + (255,))
    # Light catches the lower edge of the carving.
    for x, y in cross:
        if (x, y + 1) not in cross:
            image.putpixel((x, y + 1), CARVING_LIGHT + (255,))
    return image


def base_texture():
    """The plinth: darker stone with moss creeping over it."""
    rng = random.Random(2603)
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            dark = tuple(max(0, channel - 0x14) for channel in rng.choice(STONE))
            colour = rng.choice(MOSS) if rng.random() < (0.55 if y < 5 else 0.2) else dark
            image.putpixel((x, y), colour + (255,))
    return image


def gravestone_model():
    """Drawn for a grave whose arm points north: the stone stands in the arm's half of the block and faces south."""
    stone = f"{NAMESPACE}:block/gravestone"
    base = f"{NAMESPACE}:block/gravestone_base"

    def box(start, end, texture, cull_down=False):
        faces = {face: {"texture": texture} for face in ("north", "east", "south", "west", "up", "down")}
        if cull_down:
            faces["down"]["cullface"] = "down"
        return {"from": start, "to": end, "faces": faces}

    return {
        "parent": "minecraft:block/block",
        "ambientocclusion": True,
        "textures": {"particle": stone, "stone": stone, "base": base},
        "elements": [
            box([4, 0, 1], [12, 2, 8], "#base", cull_down=True),
            box([5, 2, 2], [11, 12, 5], "#stone"),
            box([6, 12, 2], [10, 13, 5], "#stone"),
            box([7, 13, 2], [9, 14, 5], "#stone"),
        ],
    }


def not_a_grave(direction):
    """True for every wall state except a grave: a post, or an arm on another side."""
    others = [{other: "low|tall"} for other in SIDES if other != direction]
    return {"OR": [{"up": "true"}] + others}


def blockstate(vanilla):
    parts = []
    for part in vanilla["multipart"]:
        when = part.get("when", {})
        arm = next((side for side in SIDES if side in when), None)
        if arm is None:
            parts.append(part)
        else:
            parts.append({"apply": part["apply"], "when": {"AND": [when, not_a_grave(arm)]}})
    for side in SIDES:
        grave = {other: "none" for other in SIDES if other != side}
        grave.update({"up": "false", side: "low|tall"})
        apply = {"model": f"{NAMESPACE}:block/gravestone"}
        if ROTATION[side]:
            apply["y"] = ROTATION[side]
        parts.append({"apply": apply, "when": grave})
    return {"multipart": parts}


def matches(condition, state):
    """Evaluates a multipart condition the way the client does: AND, OR, and key/value terms with | and !."""
    if "AND" in condition:
        return all(matches(term, state) for term in condition["AND"])
    if "OR" in condition:
        return any(matches(term, state) for term in condition["OR"])
    for key, value in condition.items():
        negated = value.startswith("!")
        allowed = set(value.lstrip("!").split("|"))
        if (state[key] in allowed) == negated:
            return False
    return True


def applied(blockstate, state):
    return [json.dumps(part["apply"], sort_keys=True) for part in blockstate["multipart"]
            if matches(part.get("when", {}), state)]


def check(vanilla, ours):
    """Every one of the wall's 324 states draws the same parts as vanilla, except the 12 grave states."""
    graves = 0
    for up in ("true", "false"):
        for north in ("none", "low", "tall"):
            for east in ("none", "low", "tall"):
                for south in ("none", "low", "tall"):
                    for west in ("none", "low", "tall"):
                        for waterlogged in ("true", "false"):
                            state = {"up": up, "north": north, "east": east, "south": south, "west": west,
                                     "waterlogged": waterlogged}
                            arms = sum(state[side] != "none" for side in SIDES)
                            if up == "false" and arms == 1:
                                graves += 1
                                drawn = applied(ours, state)
                                assert len(drawn) == 1 and "gravestone" in drawn[0], (state, drawn)
                            else:
                                assert applied(ours, state) == applied(vanilla, state), state
    return graves


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def main():
    with zipfile.ZipFile(sys.argv[1]) as client:
        vanilla = json.loads(client.read(f"assets/minecraft/blockstates/{WALL}.json"))
    ours = blockstate(vanilla)
    graves = check(vanilla, ours)
    print(f"checked all 324 wall states: {324 - graves} draw exactly as vanilla, {graves} draw the gravestone")
    write_json(PACK / f"minecraft/blockstates/{WALL}.json", ours)
    write_json(PACK / f"{NAMESPACE}/models/block/gravestone.json", gravestone_model())
    textures = PACK / f"{NAMESPACE}/textures/block"
    textures.mkdir(parents=True, exist_ok=True)
    stone_texture().save(textures / "gravestone.png", optimize=True)
    base_texture().save(textures / "gravestone_base.png", optimize=True)
    print("wrote the gravestone blockstate, model and textures")


if __name__ == "__main__":
    main()

"""Writes the armored chestplate item icons into the bundled resource pack.

Usage: python3 -I tools/armored_icons.py <Minecraft 26.3 client JAR>

Each icon is vanilla's chestplate icon with elytra wings drawn behind it. The item definitions follow vanilla's
own, read from the client JAR: assets/minecraft/items/<chestplate>.json selects a model by trim material, and
each of those models names the chestplate's layers and its trim texture (the "_darker" trim palette where the
trim material matches the armor). Every case and layer is kept, with one layer added underneath: the wings.

The wings are drawn here, pixel by pixel, rather than cut from Mojang's elytra texture. Only the parts that
show around the chestplate matter: a strip down each side and the wing tips beside the hem. All seven vanilla
chestplate icons share one outline, so one wing layer fits every material.
"""
import json
import sys
import zipfile
from pathlib import Path

from PIL import Image

PROJECT = Path(__file__).resolve().parent.parent
PACK = PROJECT / "src/main/resources/resourcepacks/vanilla_plus_features/assets/vanilla_plus_features"
NAMESPACE = "vanilla_plus_features"
WINGS_TEXTURE = f"{NAMESPACE}:item/armored_elytra_wings"

# Equipment material (as in the chestplate's equippable asset ID) and the vanilla chestplate item.
MATERIALS = {
    "leather": "leather_chestplate",
    "chainmail": "chainmail_chestplate",
    "copper": "copper_chestplate",
    "iron": "iron_chestplate",
    "gold": "golden_chestplate",
    "diamond": "diamond_chestplate",
    "netherite": "netherite_chestplate",
}

# The left wing; the right one is its mirror image. "o" is the outline, "l", "m" and "d" the membrane from
# light to dark. The chestplate covers columns 1 to 14 down to row 7, then narrows towards the hem, so what
# shows is the outer edge beside the sleeves and the lower wing below them, ending in a tip beside the hem.
LEFT_WING = [
    "........",
    "........",
    "........",
    "........",
    "o.......",
    "o.......",
    "o.......",
    "o.......",
    "oll.....",
    "olm.....",
    "omm.....",
    "omd.....",
    "odd.....",
    ".od.....",
    "..o.....",
    "........",
]
WING_COLOURS = {
    "o": (0x3A, 0x39, 0x44),
    "l": (0x92, 0x90, 0xB2),
    "m": (0x7A, 0x78, 0x95),
    "d": (0x5E, 0x5D, 0x70),
}
# Tint index 0 belongs to the wings now, so they get a white constant and the dye moves up one index.
WINGS_TINT = {"type": "minecraft:constant", "value": -1}


def draw_wings():
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(LEFT_WING):
        for x, pixel in enumerate(row):
            if pixel in WING_COLOURS:
                colour = WING_COLOURS[pixel] + (255,)
                image.putpixel((x, y), colour)
                image.putpixel((15 - x, y), colour)
    return image


def our_model_name(vanilla_model, chestplate, material):
    """minecraft:item/iron_chestplate_gold_trim becomes vanilla_plus_features:item/iron_armored_elytra_gold_trim."""
    path = vanilla_model.removeprefix("minecraft:item/")
    suffix = path.removeprefix(chestplate)
    return f"{NAMESPACE}:item/{material}_armored_elytra{suffix}"


def with_wings(vanilla_model_json):
    textures = vanilla_model_json["textures"]
    layers = [textures[f"layer{index}"] for index in range(len(textures))]
    return {
        "parent": vanilla_model_json["parent"],
        "textures": {f"layer{index}": texture for index, texture in enumerate([WINGS_TEXTURE] + layers)},
    }


def model_reference(vanilla_reference, chestplate, material, models):
    """Copies one {"type": "minecraft:model"} entry, pointing it at our model and shifting its tints."""
    reference = dict(vanilla_reference)
    reference["model"] = our_model_name(vanilla_reference["model"], chestplate, material)
    if "tints" in reference:
        reference["tints"] = [WINGS_TINT] + reference["tints"]
    models.add((vanilla_reference["model"], reference["model"]))
    return reference


def main(client_jar):
    (PACK / "textures/item").mkdir(parents=True, exist_ok=True)
    (PACK / "items").mkdir(parents=True, exist_ok=True)
    (PACK / "models/item").mkdir(parents=True, exist_ok=True)
    draw_wings().save(PACK / "textures/item/armored_elytra_wings.png", optimize=True)

    with zipfile.ZipFile(client_jar) as jar:
        for material, chestplate in MATERIALS.items():
            definition = json.loads(jar.read(f"assets/minecraft/items/{chestplate}.json"))
            selector = definition["model"]
            if selector["type"] != "minecraft:select" or selector["property"] != "minecraft:trim_material":
                raise SystemExit(f"{chestplate}: expected a select on trim_material, found {selector['type']}")
            models = set()
            ours = dict(selector)
            ours["cases"] = [dict(case, model=model_reference(case["model"], chestplate, material, models))
                             for case in selector["cases"]]
            ours["fallback"] = model_reference(selector["fallback"], chestplate, material, models)
            write_json(PACK / f"items/{material}_armored_elytra.json", dict(definition, model=ours))

            for vanilla_model, our_model in sorted(models):
                vanilla_json = json.loads(jar.read(f"assets/minecraft/models/{vanilla_model.removeprefix('minecraft:')}.json"))
                write_json(PACK / f"models/{our_model.removeprefix(NAMESPACE + ':')}.json", with_wings(vanilla_json))
            print(f"{material}: {len(selector['cases'])} trim materials, {len(models)} models")


def write_json(path, value):
    path.write_text(json.dumps(value, indent=2) + "\n")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    main(sys.argv[1])

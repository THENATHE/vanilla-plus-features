"""Writes the pet collar item icon into the bundled resource pack.

Usage: python3 -I tools/pet_collar.py

The icon has two layers. The strap is grey, so the item model can tint it with the collar's dyed colour (the colour
the pet's own collar had, red by default); the buckle and the tag hanging from it keep their own colours. Both are
drawn here, pixel by pixel, as rows of letters.
"""
from pathlib import Path

from PIL import Image

PROJECT = Path(__file__).resolve().parent.parent
TEXTURES = PROJECT / "src/main/resources/resourcepacks/vanilla_plus_features/assets/vanilla_plus_features/textures/item"

# A loop of leather seen from slightly above. "o" is the outline, "l", "m" and "d" the leather from light to dark.
STRAP = [
    "................",
    ".....oooooo.....",
    "...oolllllloo...",
    "..ollmmmmmmllo..",
    ".olmmoooooommlo.",
    ".olmo......omlo.",
    "olmo........omlo",
    "odmo........omdo",
    "odmo........omdo",
    ".odmo......omdo.",
    ".oddmoooooomddo.",
    "..oodddddddddo..",
    "....oooooooo....",
    "................",
    "................",
    "................",
]

# A buckle on the front of the strap, with the leather showing through it, and a round tag hanging below.
# "o" is the outline, "h" a highlight, "g" the metal and "s" its shadow.
BUCKLE = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    ".....ohhhgo.....",
    ".....og..so.....",
    ".....osssso.....",
    ".......oo.......",
    "......ohgo......",
    "......ogso......",
    ".......oo.......",
]

STRAP_COLOURS = {
    "o": (58, 58, 58, 255),
    "l": (255, 255, 255, 255),
    "m": (214, 214, 214, 255),
    "d": (160, 160, 160, 255),
}

BUCKLE_COLOURS = {
    "o": (61, 45, 16, 255),
    "h": (255, 246, 166, 255),
    "g": (234, 196, 73, 255),
    "s": (176, 128, 36, 255),
}


def draw(rows, colours):
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == 16, f"row {y} is {len(row)} pixels wide"
        for x, letter in enumerate(row):
            if letter != ".":
                image.putpixel((x, y), colours[letter])
    return image


def main():
    TEXTURES.mkdir(parents=True, exist_ok=True)
    draw(STRAP, STRAP_COLOURS).save(TEXTURES / "pet_collar_strap.png")
    draw(BUCKLE, BUCKLE_COLOURS).save(TEXTURES / "pet_collar_buckle.png")


if __name__ == "__main__":
    main()

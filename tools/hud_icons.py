"""Writes the HUD sprites for compact health and armour bars and the toughness bar.

Usage: python3 -I tools/hud_icons.py

Every sprite is drawn here pixel by pixel. The layer heart is a grey heart that the game tints with the player's
chosen layer colour, so it is kept light: a tint can only darken it. It fills the inside of vanilla's heart
container exactly, as vanilla's own coloured hearts do, so it sits in the same outline.

The toughness icon is a small riveted plate, drawn in its own colours.
"""
from pathlib import Path

from PIL import Image

PROJECT = Path(__file__).resolve().parent.parent
SPRITES = PROJECT / "src/main/resources/assets/vanilla_plus_features/textures/gui/sprites/hud"

# "h" highlight, "l" light, "m" mid, "d" dark. "." is transparent.
LAYER_HEART = [
    ".........",
    "..hl.hl..",
    ".hlllllm.",
    ".lllllmm.",
    ".lllllmm.",
    "..lllmd..",
    "...lmd...",
    "....d....",
    ".........",
]
LAYER_HEART_COLOURS = {
    "h": (0xFF, 0xFF, 0xFF),
    "l": (0xE6, 0xE6, 0xE6),
    "m": (0xC4, 0xC4, 0xC4),
    "d": (0xA0, 0xA0, 0xA0),
}

# "o" outline, "f" face, "s" shade, "r" rivet, "e" empty face.
TOUGHNESS_FULL = [
    ".ooooooo.",
    "ofrfffrfo",
    "offfffffo",
    "offfffffo",
    "offfffsso",
    ".offffso.",
    ".ofrfsro.",
    "..offso..",
    "...ooo...",
]
TOUGHNESS_COLOURS = {
    "o": (0x1E, 0x1A, 0x22),
    "f": (0x6E, 0x62, 0x78),
    "s": (0x4A, 0x40, 0x52),
    "r": (0xC8, 0xBE, 0xD2),
    "e": (0x2C, 0x28, 0x30),
}


def draw(rows, colours):
    image = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, key in enumerate(row):
            if key != ".":
                image.putpixel((x, y), colours[key] + (0xFF,))
    return image


def left_half(rows):
    """The left half of a nine-pixel icon, as vanilla's half hearts and half armour are cut."""
    return [row[:5] + "." * (len(row) - 5) for row in rows]


def empty(rows):
    """The outline with a dark face, for the parts of the bar not reached."""
    return ["".join("e" if key in "fsr" else key for key in row) for row in rows]


def half_filled(rows):
    """A full left half on an empty right half."""
    hollow = empty(rows)
    return [full_row[:5] + hollow_row[5:] for full_row, hollow_row in zip(rows, hollow)]


def main():
    SPRITES.mkdir(parents=True, exist_ok=True)
    draw(LAYER_HEART, LAYER_HEART_COLOURS).save(SPRITES / "layer_heart_full.png")
    draw(left_half(LAYER_HEART), LAYER_HEART_COLOURS).save(SPRITES / "layer_heart_half.png")
    draw(TOUGHNESS_FULL, TOUGHNESS_COLOURS).save(SPRITES / "toughness_full.png")
    draw(half_filled(TOUGHNESS_FULL), TOUGHNESS_COLOURS).save(SPRITES / "toughness_half.png")
    draw(empty(TOUGHNESS_FULL), TOUGHNESS_COLOURS).save(SPRITES / "toughness_empty.png")


if __name__ == "__main__":
    main()

"""Writes the Turtle Shell Box texture into the bundled resource pack.

Usage: python3 -I tools/turtle_shell_box.py

The texture is laid out for the game's shulker box model: a 16x12x16 lid over a 16x8x16 base. Every face is drawn here,
pixel by pixel, as rows of letters. Most faces are symmetrical, so only their left half is written down and mirrored.

The model's lid and base overlap by four pixels in the same plane. A closed box would flicker wherever both are drawn,
so the shell's scalloped rim (the last rows of LID_SIDE) and the top of the base (the first rows of BASE_SIDE) fit
into each other, and each is see-through where the other isn't. The faces inside the box stay empty.
"""
from pathlib import Path

from PIL import Image

PROJECT = Path(__file__).resolve().parent.parent
TEXTURES = PROJECT / "src/main/resources/resourcepacks/vanilla_plus_features/assets/vanilla_plus_features/textures/entity/shulker"

# The top of the shell: one large scute in the middle, others around it, and the rim.
LID_TOP = [
    "rrrrorrr",
    "rooooooo",
    "rohhlohh",
    "rohlmohl",
    "rollmooo",
    "rolmdohh",
    "rommohhl",
    "roooohll",
    "rollohll",
    "rolmohlm",
    "rolmdomm",
    "rommdooo",
    "rolmdoll",
    "rommdomm",
    "rooooooo",
    "rrrrorrr",
]

# Two scutes on each side, then the rim, which ends in scallops.
LID_SIDE = [
    "rrrrorrr",
    "oooooooo",
    "ohhhhlmo",
    "ohlllmmo",
    "ollmmmdo",
    "ommmmddo",
    "oooooooo",
    "Rrrrrrrs",
    ".srrrrs.",
    "..ssss..",
    "........",
    "........",
]

BASE_SIDE = [
    "p......p",
    "pp....pp",
    "qqqqqqqq",
    "tqpppppp",
    "tppppppp",
    "tppppppk",
    "tpppkkkk",
    "tttttttt",
]

# The turtle's belly, seen when a box is placed upside down or sideways.
BASE_BOTTOM = [
    "tttttttt",
    "tqqqqqqt",
    "tqpppppt",
    "tqppppkt",
    "tpppkkkt",
    "tttttttt",
    "tqqqqqqt",
    "tqpppppt",
    "tqpppppt",
    "tqppppkt",
    "tpppkkkt",
    "tttttttt",
    "tqqqqqqt",
    "tqppppkt",
    "tpppkkkt",
    "tttttttt",
]

COLOURS = {
    # The shell: seams, then the scutes from light to dark.
    "o": (43, 58, 26, 255),
    "h": (142, 168, 74, 255),
    "l": (116, 144, 58, 255),
    "m": (92, 120, 46, 255),
    "d": (72, 97, 37, 255),
    # Its rim, with a highlight and a shadow.
    "R": (190, 184, 98, 255),
    "r": (164, 158, 76, 255),
    "s": (124, 118, 52, 255),
    # The belly: seams, then light, middle and shaded.
    "t": (139, 110, 62, 255),
    "q": (238, 220, 160, 255),
    "p": (220, 198, 134, 255),
    "k": (192, 166, 104, 255),
}


def paint(image, left, top, half_rows):
    for y, half in enumerate(half_rows):
        assert len(half) == 8, f"row {y} is {len(half)} pixels wide"
        for x, letter in enumerate(half + half[::-1]):
            if letter != ".":
                image.putpixel((left + x, top + y), COLOURS[letter])


def main():
    image = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    paint(image, 16, 0, LID_TOP)
    paint(image, 32, 28, BASE_BOTTOM)
    for side in range(4):
        paint(image, side * 16, 16, LID_SIDE)
        paint(image, side * 16, 44, BASE_SIDE)
    TEXTURES.mkdir(parents=True, exist_ok=True)
    image.save(TEXTURES / "turtle_shell_box.png")


if __name__ == "__main__":
    main()

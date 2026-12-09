package com.thenathe.vanillaplus.chalk.mark;

/** The three drawings: a cross in the middle, arrows toward an edge or a corner. */
public enum MarkShape {
    CROSS("cross"),
    ARROW("arrow"),
    CORNER_ARROW("corner_arrow");

    private final String name;

    MarkShape(String name) {
        this.name = name;
    }

    public String modelName() {
        return name;
    }

    public static MarkShape forRegion(int region) {
        if (region == Mark.CENTER) {
            return CROSS;
        }
        int row = region / 3;
        int column = region % 3;
        return row == 1 || column == 1 ? ARROW : CORNER_ARROW;
    }
}

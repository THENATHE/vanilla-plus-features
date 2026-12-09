package com.thenathe.vanillaplus.client.advancements;

/**
 * How a list of parts is split into columns and pages: as few columns as the rows allow, balanced so the columns
 * end up about the same length, and pages only once the most columns that fit are full.
 */
public record PartsLayout(int rows, int columns, int pages) {
    public static PartsLayout of(int count, int maxRows, int maxColumns) {
        int rowLimit = Math.max(1, maxRows);
        int columnLimit = Math.max(1, maxColumns);
        if (count <= 0) {
            return new PartsLayout(0, 0, 1);
        }
        int perPage = rowLimit * columnLimit;
        if (count > perPage) {
            return new PartsLayout(rowLimit, columnLimit, Math.ceilDiv(count, perPage));
        }
        int columns = Math.ceilDiv(count, rowLimit);
        return new PartsLayout(Math.ceilDiv(count, columns), columns, 1);
    }

    public int perPage() {
        return rows * columns;
    }
}

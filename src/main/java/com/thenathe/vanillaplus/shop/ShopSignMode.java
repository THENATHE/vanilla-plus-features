package com.thenathe.vanillaplus.shop;

/** Long titles override their named option; Store/Barter explicitly select two-way trading. */
public enum ShopSignMode {
    DEFAULT("[Shop]"), HELD("[Shop - Held]"), CLICK("[Shop - Click]"), ONE_WAY("[Shop - 1 Way]"),
    VENDOR("[Vendor]"), STORE("[Store]"), BARTER("[Barter]"), DONATE("[Donate]");

    private final String title;
    ShopSignMode(String title) { this.title = title; }
    public String title() { return title; }
    public boolean byHeldItem(boolean configured) {
        if (this == HELD || this == BARTER) return true;
        if (this == CLICK || this == STORE) return false;
        return configured;
    }
    public boolean buyOnly(boolean configured) {
        if (this == STORE || this == BARTER) return false;
        return this == ONE_WAY || this == VENDOR || configured;
    }
    public static ShopSignMode parse(String line) {
        if (line == null) return null;
        for (ShopSignMode mode : values()) if (mode.title.equalsIgnoreCase(line.strip())) return mode;
        return null;
    }
}

package com.thenathe.vanillaplus.hoppers;

/** Added to every hopper block entity: the module layout it keeps up to date as its slots change. */
public interface ModuleHopper {
    /**
     * The hopper's module layout while the feature is on, or {@link ModuleLayout#NONE}. A hopper with no module
     * answers from one cached byte, so plain hoppers pay nothing for the feature.
     */
    byte vanillaPlus$activeLayout();
}

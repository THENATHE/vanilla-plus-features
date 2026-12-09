package com.thenathe.vanillaplus.trees;

/** When chopping a tree's log with an axe fells the whole tree. Each player picks their own. */
public enum FellingTrigger {
    UNLESS_CROUCHING("unless_crouching"),
    WHEN_CROUCHING("when_crouching"),
    OFF("off");

    private final String id;

    FellingTrigger(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public boolean fells(boolean crouching) {
        return switch (this) {
            case UNLESS_CROUCHING -> !crouching;
            case WHEN_CROUCHING -> crouching;
            case OFF -> false;
        };
    }

    /** The trigger with this id, or {@code fallback} for an unknown or missing one. */
    public static FellingTrigger byId(String id, FellingTrigger fallback) {
        for (FellingTrigger trigger : values()) {
            if (trigger.id.equals(id)) {
                return trigger;
            }
        }
        return fallback;
    }
}

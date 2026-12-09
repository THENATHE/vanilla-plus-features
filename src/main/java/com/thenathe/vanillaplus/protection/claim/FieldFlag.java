package com.thenathe.vanillaplus.protection.claim;

import com.thenathe.vanillaplus.protection.config.FieldDefinition;

import java.util.Locale;

public enum FieldFlag {
	PREVENT_BREAK("preventBreak"),
	PREVENT_PLACE("preventPlace"),
	PREVENT_USE("preventUse"),
	PREVENT_DOORS("preventDoors"),
	PREVENT_FENCE_GATES("preventFenceGates"),
	PROTECT_CONTAINERS("protectContainers"),
	PROTECT_ENTITIES("protectEntities"),
	PREVENT_PVP("preventPvp"),
	PREVENT_EXPLOSIONS("preventExplosions"),
	PREVENT_FIRE("preventFire"),
	PREVENT_FLUID_FLOW("preventFluidFlow"),
	PREVENT_MOB_SPAWN("preventMobSpawn"),
	PREVENT_MOB_DAMAGE("preventMobDamage"),
	SNITCH("snitch");

	private final String configName;

	FieldFlag(final String configName) {
		this.configName = configName;
	}

	public String configName() {
		return configName;
	}

	public boolean configured(final FieldDefinition definition) {
		return switch (this) {
			case PREVENT_BREAK -> definition.preventBreak;
			case PREVENT_PLACE -> definition.preventPlace;
			case PREVENT_USE -> definition.preventUse;
			case PREVENT_DOORS -> definition.preventDoors;
			case PREVENT_FENCE_GATES -> definition.preventFenceGates;
			case PROTECT_CONTAINERS -> definition.protectContainers;
			case PROTECT_ENTITIES -> definition.protectEntities;
			case PREVENT_PVP -> definition.preventPvp;
			case PREVENT_EXPLOSIONS -> definition.preventExplosions;
			case PREVENT_FIRE -> definition.preventFire;
			case PREVENT_FLUID_FLOW -> definition.preventFluidFlow;
			case PREVENT_MOB_SPAWN -> definition.preventMobSpawn;
			case PREVENT_MOB_DAMAGE -> definition.preventMobDamage;
			case SNITCH -> definition.snitch;
		};
	}

	public static FieldFlag parse(final String value) {
		if (value == null) return null;
		String normalized = value.replace("-", "").replace("_", "").toLowerCase(Locale.ROOT);
		FieldFlag alias = switch (normalized) {
			case "use", "buttons", "controls" -> PREVENT_USE;
			case "door", "doors", "trapdoor", "trapdoors" -> PREVENT_DOORS;
			case "gate", "gates", "fencegate", "fencegates" -> PREVENT_FENCE_GATES;
			case "container", "containers", "storage" -> PROTECT_CONTAINERS;
			default -> null;
		};
		if (alias != null) return alias;
		for (FieldFlag flag : values()) {
			String candidate = flag.configName.replace("-", "").replace("_", "").toLowerCase(Locale.ROOT);
			if (candidate.equals(normalized)) return flag;
		}
		return null;
	}
}

package com.thenathe.vanillaplus.protection.field;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Stream;

public enum AccessLevel {
	ALL("all"),
	BUILD("build"),
	USE("use"),
	DOORS("doors"),
	GATES("gates"),
	CONTAINERS("containers"),
	ENTITIES("entities"),
	PVP("pvp");

	private final String commandName;

	AccessLevel(final String commandName) {
		this.commandName = commandName;
	}

	public String commandName() {
		return commandName;
	}

	public static AccessLevel parse(final String value) {
		if (value == null) return null;
		return switch (value.toLowerCase(Locale.ROOT)) {
			case "all", "full", "trusted" -> ALL;
			case "build", "building", "blocks" -> BUILD;
			case "use", "controls", "redstone" -> USE;
			case "door", "doors", "trapdoor", "trapdoors" -> DOORS;
			case "gate", "gates", "fencegate", "fencegates" -> GATES;
			case "container", "containers", "storage" -> CONTAINERS;
			case "entity", "entities", "mobs" -> ENTITIES;
			case "pvp", "combat" -> PVP;
			default -> null;
		};
	}

	public static Stream<String> commandNames() {
		return Arrays.stream(values()).map(AccessLevel::commandName);
	}
}

package com.thenathe.vanillaplus.protection.config;

import java.util.concurrent.atomic.AtomicReference;

/** Exercises temporary overrides without loading Fabric, a server, or touching config files. */
public final class DebugSettingsTest {
	private static int checks;
	private DebugSettingsTest() { }

	public static void main(final String[] args) {
		boolean[] persisted = {false, true};
		AtomicReference<boolean[]> config = new AtomicReference<>(persisted);
		DebugSettings debug = new DebugSettings(() -> config.get()[0], () -> config.get()[1]);
		require(!debug.consoleEnabled() && debug.opsEnabled(), "initial values follow separate config defaults");
		require(debug.mode(DebugSettings.Scope.CONSOLE) == DebugSettings.Mode.CONFIG
			&& debug.mode(DebugSettings.Scope.OPS) == DebugSettings.Mode.CONFIG, "initial status identifies config defaults");

		debug.set(DebugSettings.Scope.CONSOLE, DebugSettings.Mode.ON);
		require(debug.consoleEnabled() && debug.opsEnabled(), "console can be enabled independently");
		require(debug.mode(DebugSettings.Scope.OPS) == DebugSettings.Mode.CONFIG, "console override leaves ops mode alone");
		debug.set(DebugSettings.Scope.OPS, DebugSettings.Mode.OFF);
		require(debug.consoleEnabled() && !debug.opsEnabled(), "ops can be disabled independently");
		require(!persisted[0] && persisted[1], "overrides never alter persistent defaults");

		config.set(new boolean[]{false, true});
		require(debug.consoleEnabled() && !debug.opsEnabled(), "reloading config retains explicit on and off overrides");
		debug.set(DebugSettings.Scope.CONSOLE, DebugSettings.Mode.CONFIG);
		require(!debug.consoleEnabled() && !debug.opsEnabled(), "scoped reset restores only its own configured value");
		config.set(new boolean[]{true, true});
		require(debug.consoleEnabled() && !debug.opsEnabled(), "non-overridden scope follows replacement config immediately");
		debug.set(DebugSettings.Scope.OPS, DebugSettings.Mode.CONFIG);
		require(debug.opsEnabled(), "reset reads latest config rather than original startup value");

		debug.setAll(DebugSettings.Mode.OFF);
		require(!debug.consoleEnabled() && !debug.opsEnabled(), "global disable overrides enabled config");
		require(debug.mode(DebugSettings.Scope.CONSOLE) == DebugSettings.Mode.OFF
			&& debug.mode(DebugSettings.Scope.OPS) == DebugSettings.Mode.OFF, "global disable records both temporary modes");
		config.set(new boolean[]{false, false});
		debug.setAll(DebugSettings.Mode.ON);
		require(debug.consoleEnabled() && debug.opsEnabled(), "global enable overrides disabled config");
		debug.setAll(DebugSettings.Mode.CONFIG);
		require(!debug.consoleEnabled() && !debug.opsEnabled(), "global reset restores both defaults");

		debug.setAll(DebugSettings.Mode.ON);
		debug.clear();
		require(!debug.consoleEnabled() && !debug.opsEnabled(), "server shutdown cleanup removes overrides");
		require(debug.mode(DebugSettings.Scope.CONSOLE) == DebugSettings.Mode.CONFIG
			&& debug.mode(DebugSettings.Scope.OPS) == DebugSettings.Mode.CONFIG, "cleanup resets status to config");
		config.set(new boolean[]{true, false});
		require(debug.consoleEnabled() && !debug.opsEnabled(), "next server session follows fresh defaults");
		require(!persisted[0] && persisted[1], "original saved config remains untouched throughout overrides");
		System.out.println("Temporary debug regression checks passed: " + checks);
	}

	private static void require(final boolean condition, final String message) {
		checks++;
		if (!condition) throw new AssertionError(message);
	}
}

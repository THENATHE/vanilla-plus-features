package com.thenathe.vanillaplus.protection.config;

import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Server-session overrides. Suppliers keep config reloads live without persisting overrides. */
public final class DebugSettings {
	public enum Scope { CONSOLE, OPS }
	public enum Mode { ON, OFF, CONFIG }

	private final BooleanSupplier configuredConsole;
	private final BooleanSupplier configuredOps;
	private Mode consoleMode = Mode.CONFIG;
	private Mode opsMode = Mode.CONFIG;

	public DebugSettings(final BooleanSupplier configuredConsole, final BooleanSupplier configuredOps) {
		this.configuredConsole = Objects.requireNonNull(configuredConsole);
		this.configuredOps = Objects.requireNonNull(configuredOps);
	}

	public boolean consoleEnabled() {
		return enabled(consoleMode, configuredConsole);
	}

	public boolean opsEnabled() {
		return enabled(opsMode, configuredOps);
	}

	public Mode mode(final Scope scope) {
		return switch (scope) {
			case CONSOLE -> consoleMode;
			case OPS -> opsMode;
		};
	}

	public void set(final Scope scope, final Mode mode) {
		Objects.requireNonNull(mode);
		switch (scope) {
			case CONSOLE -> consoleMode = mode;
			case OPS -> opsMode = mode;
		}
	}

	public void setAll(final Mode mode) {
		set(Scope.CONSOLE, mode);
		set(Scope.OPS, mode);
	}

	public void clear() {
		setAll(Mode.CONFIG);
	}

	private static boolean enabled(final Mode mode, final BooleanSupplier configured) {
		return switch (mode) {
			case ON -> true;
			case OFF -> false;
			case CONFIG -> configured.getAsBoolean();
		};
	}
}

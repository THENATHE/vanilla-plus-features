package com.thenathe.vanillaplus.protection.field;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

public final class PlayerAccess {
	public String playerName;
	public Set<AccessLevel> levels = new LinkedHashSet<>();

	public PlayerAccess() {
	}

	public PlayerAccess(final String playerName, final AccessLevel level) {
		this.playerName = playerName;
		grant(level);
	}

	public boolean has(final AccessLevel level) {
		if (levels == null) return false;
		if (level != AccessLevel.ALL) return levels.contains(level);
		return Arrays.stream(AccessLevel.values())
			.filter(candidate -> candidate != AccessLevel.ALL)
			.allMatch(levels::contains);
	}

	public boolean grant(final AccessLevel level) {
		normalize();
		if (level == AccessLevel.ALL) {
			boolean changed = false;
			for (AccessLevel candidate : AccessLevel.values()) {
				if (candidate != AccessLevel.ALL) changed |= levels.add(candidate);
			}
			return changed;
		}
		return levels.add(level);
	}

	public boolean revoke(final AccessLevel level) {
		normalize();
		if (level == AccessLevel.ALL) {
			boolean changed = !levels.isEmpty();
			levels.clear();
			return changed;
		}
		return levels.remove(level);
	}

	public boolean isEmpty() {
		return levels == null || levels.isEmpty();
	}

	public void normalize() {
		if (levels == null) levels = new LinkedHashSet<>();
		levels.remove(null);
		if (levels.remove(AccessLevel.ALL)) {
			Arrays.stream(AccessLevel.values())
				.filter(candidate -> candidate != AccessLevel.ALL)
				.forEach(levels::add);
		}
	}

	public String display() {
		normalize();
		if (has(AccessLevel.ALL)) return playerName + " [all]";
		return playerName + " [" + Arrays.stream(AccessLevel.values())
			.filter(level -> level != AccessLevel.ALL)
			.filter(levels::contains)
			.map(AccessLevel::commandName)
			.collect(Collectors.joining(", ")) + "]";
	}
}

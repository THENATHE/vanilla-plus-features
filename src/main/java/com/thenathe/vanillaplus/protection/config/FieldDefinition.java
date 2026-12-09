package com.thenathe.vanillaplus.protection.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A configurable PreciousStones field type. Every type uses an existing vanilla
 * block so clients do not need this mod or a registry compatibility layer.
 */
public final class FieldDefinition {
	public String id = "field";
	public String title = "Protection Field";
	public String block = "minecraft:diamond_block";
	public int radius = 10;
	public int height = 0;
	public int radiusIncreasePerAdditionalStone = -1;
	public boolean fullHeight = false;
	public int maxPerPlayer = 0;
	public boolean requireSneaking = true;
	public boolean requireIssuedStone = false;
	public String requiredPermission = "";

	public boolean preventBreak = true;
	public boolean preventPlace = true;
	public boolean preventUse = true;
	public boolean preventDoors = true;
	public boolean preventFenceGates = true;
	public boolean protectContainers = true;
	public boolean protectEntities = true;
	public boolean preventPvp = true;
	public boolean preventExplosions = true;
	public boolean preventFire = true;
	public boolean preventFluidFlow = true;
	public boolean preventMobSpawn = false;
	public boolean preventMobDamage = false;
	public boolean snitch = false;
	public List<String> toggleableFlags = new ArrayList<>();
	public List<String> disabledByDefault = new ArrayList<>();

	public String normalizedId() {
		return id == null ? "field" : id.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
	}

	public int effectiveHeight() {
		return height > 0 ? height : radius * 2 + 1;
	}
}

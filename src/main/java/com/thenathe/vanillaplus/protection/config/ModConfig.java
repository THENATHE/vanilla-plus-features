package com.thenathe.vanillaplus.protection.config;

import java.util.ArrayList;
import java.util.List;

public final class ModConfig {
	public static final int CURRENT_VERSION = 5;
	public int configVersion = CURRENT_VERSION;
	public String messagePrefix = "[Protection] ";
	/** Optional technical diagnostics in the server console. */
	public boolean debug = false;
	/** Optional technical chat details for operators, independently of console debug. */
	public boolean debugForOps = false;
	/** Select direction using the plain item held in the main hand instead of the mouse button. */
	public boolean shopTradeByHeldItem = false;
	/** Permit only buying the sign's top item with its bottom item, for all shops. */
	public boolean shopBuyOnly = false;
	public String inspectionItem = "minecraft:stick";
	public boolean publicFieldInfo = false;
	public boolean notifyOnDeniedAction = true;
	public boolean autoVisualizeOnCreate = true;
	public boolean autoVisualizeOnConflict = true;
	public boolean preventPlaceEverywhere = false;
	public boolean preventBreakEverywhere = false;
	public int commandTargetDistance = 12;
	public int visualizationSeconds = 15;
	/** Send boundary particles up to 512 blocks away; false restores the vanilla 32-block range. */
	public boolean visualizationLongDistance = true;
	public int maxSnitchEntries = 100;
	public List<String> disabledDimensions = new ArrayList<>();
	public List<String> unbreakableBlocks = new ArrayList<>();
	public List<FieldDefinition> fieldTypes = new ArrayList<>();

	public static ModConfig defaults() {
		ModConfig config = new ModConfig();

		FieldDefinition city = new FieldDefinition();
		city.id = "city_protection";
		city.title = "Protection Field";
		city.block = "minecraft:diamond_block";
		city.radius = 10;
		city.height = 15;
		city.radiusIncreasePerAdditionalStone = 5;
		city.maxPerPlayer = 15;
		city.snitch = true;
		city.toggleableFlags = new ArrayList<>(List.of(
			"preventUse", "preventDoors", "preventFenceGates", "protectContainers", "preventPvp", "snitch"
		));
		config.fieldTypes.add(city);

		return config;
	}
}

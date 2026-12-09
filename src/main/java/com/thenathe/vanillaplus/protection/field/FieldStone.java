package com.thenathe.vanillaplus.protection.field;

import net.minecraft.core.BlockPos;
import com.thenathe.vanillaplus.protection.config.FieldDefinition;

import java.util.Objects;

/** A persisted physical block that contributes to one connected claim. */
public final class FieldStone {
	public int x;
	public int y;
	public int z;
	public String blockId;
	public String typeId;
	public int horizontalExpansion;
	public int verticalExpansion;
	/** Older uniform claims did not persist per-stone contributions. */
	public boolean expansionInitialized;

	public FieldStone() {
	}

	public FieldStone(final BlockPos pos) {
		this(pos.getX(), pos.getY(), pos.getZ());
	}

	public FieldStone(final int x, final int y, final int z) {
		this.x = x;
		this.y = y;
		this.z = z;
	}

	public static FieldStone create(final BlockPos pos, final FieldDefinition definition, final boolean vertical) {
		FieldStone stone = new FieldStone(pos);
		stone.blockId = definition.block;
		stone.typeId = definition.normalizedId();
		stone.horizontalExpansion = vertical ? 0 : Math.max(0, definition.radiusIncreasePerAdditionalStone);
		stone.verticalExpansion = vertical ? Math.max(0, definition.radius) : 0;
		stone.expansionInitialized = true;
		return stone;
	}

	public BlockPos pos() {
		return new BlockPos(x, y, z);
	}

	@Override
	public boolean equals(final Object other) {
		return other instanceof FieldStone stone && x == stone.x && y == stone.y && z == stone.z;
	}

	@Override
	public int hashCode() {
		return Objects.hash(x, y, z);
	}
}

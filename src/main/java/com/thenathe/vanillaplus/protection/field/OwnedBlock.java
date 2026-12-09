package com.thenathe.vanillaplus.protection.field;

import net.minecraft.core.BlockPos;

import java.time.Instant;
import java.util.UUID;

public final class OwnedBlock {
	public String dimension;
	public int x;
	public int y;
	public int z;
	public String block;
	public UUID ownerId;
	public String ownerName;
	public long createdAt;

	public OwnedBlock() {
	}

	public OwnedBlock(
		final String dimension,
		final BlockPos pos,
		final String block,
		final UUID ownerId,
		final String ownerName
	) {
		this.dimension = dimension;
		this.x = pos.getX();
		this.y = pos.getY();
		this.z = pos.getZ();
		this.block = block;
		this.ownerId = ownerId;
		this.ownerName = ownerName;
		this.createdAt = Instant.now().toEpochMilli();
	}

	public BlockPos pos() {
		return new BlockPos(x, y, z);
	}
}

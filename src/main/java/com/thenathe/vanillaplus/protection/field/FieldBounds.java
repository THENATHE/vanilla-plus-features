package com.thenathe.vanillaplus.protection.field;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

public record FieldBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
	public FieldBounds {
		if (minX > maxX || minY > maxY || minZ > maxZ) {
			throw new IllegalArgumentException("Minimum field coordinates must not exceed maximum coordinates");
		}
	}

	public boolean contains(final BlockPos pos) {
		return contains(pos.getX(), pos.getY(), pos.getZ());
	}

	public boolean contains(final double x, final double y, final double z) {
		return x >= minX && x < maxX + 1.0D
			&& y >= minY && y < maxY + 1.0D
			&& z >= minZ && z < maxZ + 1.0D;
	}

	public boolean intersects(final FieldBounds other) {
		return minX <= other.maxX && maxX >= other.minX
			&& minY <= other.maxY && maxY >= other.minY
			&& minZ <= other.maxZ && maxZ >= other.minZ;
	}

	public long volume() {
		return (long) (maxX - minX + 1)
			* (long) (maxY - minY + 1)
			* (long) (maxZ - minZ + 1);
	}

	public int minChunkX() {
		return minX >> 4;
	}

	public int maxChunkX() {
		return maxX >> 4;
	}

	public int minChunkZ() {
		return minZ >> 4;
	}

	public int maxChunkZ() {
		return maxZ >> 4;
	}

	public long chunkKey(final int chunkX, final int chunkZ) {
		return ChunkPos.pack(chunkX, chunkZ);
	}
}

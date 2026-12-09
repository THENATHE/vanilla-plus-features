package com.thenathe.vanillaplus.protection.field;

public final class SnitchEntry {
	public long timestamp;
	public String playerId;
	public String playerName;
	public String action;
	public int x;
	public int y;
	public int z;

	public SnitchEntry() {
	}

	public SnitchEntry(
		final long timestamp,
		final String playerId,
		final String playerName,
		final String action,
		final int x,
		final int y,
		final int z
	) {
		this.timestamp = timestamp;
		this.playerId = playerId;
		this.playerName = playerName;
		this.action = action;
		this.x = x;
		this.y = y;
		this.z = z;
	}
}

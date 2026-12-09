package com.thenathe.vanillaplus.protection.field;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.thenathe.vanillaplus.protection.ProtectionAndShops;
import com.thenathe.vanillaplus.protection.storage.MetadataDatabase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class FieldStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private final Map<UUID, ProtectionField> fields = new LinkedHashMap<>();
	private final Map<String, Map<Long, Set<UUID>>> chunkIndex = new HashMap<>();
	private final Map<String, UUID> stoneIndex = new HashMap<>();
	private final Set<UUID> placementDisabled = new LinkedHashSet<>();
	private final Map<String, OwnedBlock> ownedBlocks = new LinkedHashMap<>();
	private Path path;
	private boolean dirty;
	private boolean writable = true;

	/** SQLite is authoritative; legacy JSON files are deliberately left untouched. */
	public void load(final MinecraftServer server) {
		clear();
		path = ProtectionAndShops.DATABASE.path();
		try {
			for (var row : ProtectionAndShops.DATABASE.read(MetadataDatabase.Table.CLAIMS).entrySet()) {
				ProtectionField field = GSON.fromJson(row.getValue(), ProtectionField.class);
				if (!isValid(field) || !row.getKey().equals(field.id.toString()))
					throw new IllegalStateException("Invalid claim ownership record " + row.getKey());
				if (field.stoneBlockId == null) {
					var definition = ProtectionAndShops.CONFIG.byId(field.typeId);
					if (definition != null) field.stoneBlockId = definition.block;
				}
				field.initializeStoneMetadata();
				for (var level : server.getAllLevels()) {
					if (!level.dimension().identifier().toString().equals(field.dimension)) continue;
					field.worldMinY = level.getMinY();
					field.worldMaxY = level.getMaxY() - 1;
					field.minY = Math.max(field.worldMinY, field.minY);
					field.maxY = Math.min(field.worldMaxY, field.maxY);
					break;
				}
				if (!validStoneGeometry(field)) throw new IllegalStateException("Invalid claim stone geometry " + row.getKey());
				fields.put(field.id, field);
			}
			for (var row : ProtectionAndShops.DATABASE.read(MetadataDatabase.Table.PLACEMENT_DISABLED).entrySet()) {
				if (!"true".equals(row.getValue())) throw new IllegalStateException("Invalid placement preference");
				placementDisabled.add(UUID.fromString(row.getKey()));
			}
			for (var row : ProtectionAndShops.DATABASE.read(MetadataDatabase.Table.OWNED_BLOCKS).entrySet()) {
				OwnedBlock block = GSON.fromJson(row.getValue(), OwnedBlock.class);
				if (block == null || block.dimension == null || block.ownerId == null || block.ownerName == null
					|| block.block == null || !row.getKey().equals(ownedBlockKey(block.dimension, block.pos())))
					throw new IllegalStateException("Invalid owned-block record " + row.getKey());
				ownedBlocks.put(row.getKey(), block);
			}
			rebuildIndex();
			markDirty();
			if (ProtectionAndShops.DEBUG.consoleEnabled()) ProtectionAndShops.LOGGER.info("Loaded {} fields from {}.", fields.size(), path);
		} catch (Exception failure) {
			fields.clear(); chunkIndex.clear(); stoneIndex.clear(); placementDisabled.clear(); ownedBlocks.clear();
			writable = false;
			throw new IllegalStateException("Cannot safely load claim ownership from " + path, failure);
		}
	}

	public void save() {
		if (!writable || path == null || !dirty) return;
		Map<MetadataDatabase.Table, Map<String, String>> tables = new java.util.EnumMap<>(MetadataDatabase.Table.class);
		Map<String, String> claims = new LinkedHashMap<>();
		for (ProtectionField field : fields.values()) claims.put(field.id.toString(), GSON.toJson(field));
		tables.put(MetadataDatabase.Table.CLAIMS, claims);
		Map<String, String> placement = new LinkedHashMap<>();
		for (UUID player : placementDisabled) placement.put(player.toString(), "true");
		tables.put(MetadataDatabase.Table.PLACEMENT_DISABLED, placement);
		Map<String, String> owned = new LinkedHashMap<>();
		for (var block : ownedBlocks.entrySet()) owned.put(block.getKey(), GSON.toJson(block.getValue()));
		tables.put(MetadataDatabase.Table.OWNED_BLOCKS, owned);
		ProtectionAndShops.DATABASE.synchronize(tables);
		dirty = false;
	}

	public void clear() {
		fields.clear();
		chunkIndex.clear();
		stoneIndex.clear();
		placementDisabled.clear();
		ownedBlocks.clear();
		path = null;
		dirty = false;
		writable = true;
	}

	public void add(final ProtectionField field) {
		if (!writable) return;
		fields.put(field.id, field);
		index(field);
		markDirty();
	}

	public ProtectionField remove(final UUID fieldId) {
		if (!writable) return null;
		ProtectionField removed = fields.remove(fieldId);
		if (removed != null) {
			unindex(removed);
			markDirty();
		}
		return removed;
	}

	public void updateStructure(
		final ProtectionField field,
		final List<FieldStone> stones,
		final FieldBounds bounds
	) {
		if (!writable) return;
		unindex(field);
		field.stones = new ArrayList<>(stones);
		field.minX = bounds.minX();
		field.minY = bounds.minY();
		field.minZ = bounds.minZ();
		field.maxX = bounds.maxX();
		field.maxY = bounds.maxY();
		field.maxZ = bounds.maxZ();
		index(field);
		markDirty();
	}

	public ProtectionField byId(final UUID id) {
		return fields.get(id);
	}

	// The lookups below find nothing while protection is switched off, which leaves every claim inert without
	// touching the stored data. Commands that list or edit claims are hidden while it is off.
	public ProtectionField atStone(final String dimension, final BlockPos pos) {
		if (!ProtectionAndShops.protectionEnabled()) return null;
		UUID id = stoneIndex.get(stoneKey(dimension, pos));
		return id == null ? null : fields.get(id);
	}

	public List<ProtectionField> at(final String dimension, final BlockPos pos) {
		return at(dimension, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
	}

	public List<ProtectionField> at(final String dimension, final double x, final double y, final double z) {
		if (!ProtectionAndShops.protectionEnabled()) return List.of();
		BlockPos pos = BlockPos.containing(x, y, z);
		List<ProtectionField> result = new ArrayList<>();
		for (ProtectionField field : inChunk(dimension, pos)) {
			if (field.enabled && field.contains(x, y, z)) {
				result.add(field);
			}
		}
		result.sort(Comparator.comparingLong((ProtectionField field) -> field.bounds().volume()).thenComparing(field -> field.id));
		return result;
	}

	public List<ProtectionField> intersecting(final String dimension, final FieldBounds bounds) {
		Set<UUID> candidates = new LinkedHashSet<>();
		Map<Long, Set<UUID>> dimensionIndex = chunkIndex.get(dimension);
		if (dimensionIndex == null) {
			return List.of();
		}
		for (int x = bounds.minChunkX(); x <= bounds.maxChunkX(); x++) {
			for (int z = bounds.minChunkZ(); z <= bounds.maxChunkZ(); z++) {
				Set<UUID> bucket = dimensionIndex.get(ChunkPos.pack(x, z));
				if (bucket != null) candidates.addAll(bucket);
			}
		}
		List<ProtectionField> result = new ArrayList<>();
		for (UUID id : candidates) {
			ProtectionField field = fields.get(id);
			if (field != null && field.bounds().intersects(bounds)) result.add(field);
		}
		result.sort(Comparator.comparingLong((ProtectionField field) -> field.bounds().volume()).thenComparing(field -> field.id));
		return result;
	}

	public List<ProtectionField> ownedBy(final UUID ownerId) {
		return fields.values().stream()
			.filter(field -> ownerId.equals(field.ownerId))
			.sorted(Comparator.comparingLong(field -> field.createdAt))
			.toList();
	}

	public long countOwned(final UUID ownerId, final String typeId) {
		return fields.values().stream()
			.filter(field -> ownerId.equals(field.ownerId) && typeId.equals(field.typeId))
			.count();
	}

	public Collection<ProtectionField> all() {
		return List.copyOf(fields.values());
	}

	public boolean placementEnabled(final UUID playerId) {
		return !placementDisabled.contains(playerId);
	}

	public void setPlacementEnabled(final UUID playerId, final boolean enabled) {
		if (!writable) return;
		if (enabled) placementDisabled.remove(playerId); else placementDisabled.add(playerId);
		markDirty();
	}

	public void markDirty() {
		if (writable) dirty = true;
	}

	public void addOwnedBlock(final OwnedBlock block) {
		if (!writable) return;
		ownedBlocks.put(ownedBlockKey(block.dimension, block.pos()), block);
		markDirty();
	}

	public OwnedBlock ownedBlockAt(final String dimension, final BlockPos pos) {
		if (!ProtectionAndShops.protectionEnabled()) return null;
		return ownedBlocks.get(ownedBlockKey(dimension, pos));
	}

	public OwnedBlock removeOwnedBlock(final String dimension, final BlockPos pos) {
		if (!writable) return null;
		OwnedBlock removed = ownedBlocks.remove(ownedBlockKey(dimension, pos));
		if (removed != null) markDirty();
		return removed;
	}

	private static String ownedBlockKey(final String dimension, final BlockPos pos) {
		return dimension + '|' + pos.getX() + '|' + pos.getY() + '|' + pos.getZ();
	}

	private static String stoneKey(final String dimension, final BlockPos pos) {
		return dimension + '|' + pos.getX() + '|' + pos.getY() + '|' + pos.getZ();
	}

	private Collection<ProtectionField> inChunk(final String dimension, final BlockPos pos) {
		Map<Long, Set<UUID>> dimensionIndex = chunkIndex.get(dimension);
		if (dimensionIndex == null) return List.of();
		Set<UUID> ids = dimensionIndex.get(ChunkPos.pack(pos));
		if (ids == null) return List.of();
		List<ProtectionField> result = new ArrayList<>(ids.size());
		for (UUID id : ids) {
			ProtectionField field = fields.get(id);
			if (field != null) result.add(field);
		}
		return result;
	}

	private void rebuildIndex() {
		chunkIndex.clear();
		stoneIndex.clear();
		for (ProtectionField field : fields.values()) index(field);
		auditOverlaps();
	}

	private void auditOverlaps() {
		Set<String> reported = new HashSet<>();
		for (ProtectionField field : fields.values()) {
			for (ProtectionField other : intersecting(field.dimension, field.bounds())) {
				if (field.id.equals(other.id)) continue;
				String first = field.id.compareTo(other.id) < 0 ? field.id.toString() : other.id.toString();
				String second = field.id.compareTo(other.id) < 0 ? other.id.toString() : field.id.toString();
				if (reported.add(first + '|' + second)) {
					ProtectionAndShops.LOGGER.warn(
						"Grandfathered overlapping claims {} ({},{},{}) and {} ({},{},{}); new changes cannot increase this overlap.",
						field.id, field.anchorX, field.anchorY, field.anchorZ,
						other.id, other.anchorX, other.anchorY, other.anchorZ
					);
				}
			}
		}
	}

	private void index(final ProtectionField field) {
		Map<Long, Set<UUID>> dimensionIndex = chunkIndex.computeIfAbsent(field.dimension, ignored -> new HashMap<>());
		FieldBounds bounds = field.bounds();
		for (int x = bounds.minChunkX(); x <= bounds.maxChunkX(); x++) {
			for (int z = bounds.minChunkZ(); z <= bounds.maxChunkZ(); z++) {
				dimensionIndex.computeIfAbsent(ChunkPos.pack(x, z), ignored -> new LinkedHashSet<>()).add(field.id);
			}
		}
		for (FieldStone stone : field.stones) {
			String key = stoneKey(field.dimension, stone.pos());
			UUID previous = stoneIndex.putIfAbsent(key, field.id);
			if (previous != null && !previous.equals(field.id)) {
				ProtectionAndShops.LOGGER.warn("Field stones {} and {} share position {}.", previous, field.id, key);
			}
		}
	}

	private void unindex(final ProtectionField field) {
		Map<Long, Set<UUID>> dimensionIndex = chunkIndex.get(field.dimension);
		if (dimensionIndex != null) {
			FieldBounds bounds = field.bounds();
			for (int x = bounds.minChunkX(); x <= bounds.maxChunkX(); x++) {
				for (int z = bounds.minChunkZ(); z <= bounds.maxChunkZ(); z++) {
					long key = ChunkPos.pack(x, z);
					Set<UUID> bucket = dimensionIndex.get(key);
					if (bucket != null) {
						bucket.remove(field.id);
						if (bucket.isEmpty()) dimensionIndex.remove(key);
					}
				}
			}
			if (dimensionIndex.isEmpty()) chunkIndex.remove(field.dimension);
		}
		for (FieldStone stone : field.stones) {
			stoneIndex.remove(stoneKey(field.dimension, stone.pos()), field.id);
		}
	}

	public boolean writable() {
		return writable;
	}

	private boolean validStoneGeometry(final ProtectionField field) {
		if (field.baseMinX > field.baseMaxX || field.baseMinY > field.baseMaxY || field.baseMinZ > field.baseMaxZ
			|| field.worldMinY > field.worldMaxY || field.minY > field.maxY) return false;
		Set<BlockPos> positions = new HashSet<>();
		for (FieldStone stone : field.stones) {
			if (stone.horizontalExpansion < 0 || stone.verticalExpansion < 0
				|| stone.horizontalExpansion > 0 && stone.verticalExpansion > 0
				|| stone.typeId == null || stone.typeId.isBlank()
				|| stone.blockId != null && Identifier.tryParse(stone.blockId) == null
				|| !field.contains(stone.pos()) || !positions.add(stone.pos())) return false;
		}
		if (!field.bounds().equals(field.boundsForStones(field.stones))) return false;
		Set<BlockPos> visited = new HashSet<>();
		var queue = new java.util.ArrayDeque<BlockPos>();
		queue.add(field.stones.getFirst().pos());
		while (!queue.isEmpty()) {
			BlockPos pos = queue.removeFirst();
			if (!visited.add(pos)) continue;
			for (Direction direction : Direction.values()) {
				BlockPos neighbor = pos.relative(direction);
				if (positions.contains(neighbor) && !visited.contains(neighbor)) queue.addLast(neighbor);
			}
		}
		return visited.size() == positions.size();
	}

	private boolean isValid(final ProtectionField field) {
		if (field == null || field.id == null || field.typeId == null || field.typeId.isBlank()
			|| field.dimension == null || field.dimension.isBlank() || field.ownerId == null || field.ownerName == null
			|| field.minX > field.maxX || field.minY > field.maxY || field.minZ > field.maxZ
			|| field.stones == null || field.stones.isEmpty() || field.stones.stream().anyMatch(java.util.Objects::isNull)
			|| field.allowedPlayers == null || field.flagOverrides == null || field.snitchEntries == null) return false;
		for (var access : field.allowedPlayers.entrySet()) {
			if (access.getKey() == null || access.getValue() == null || access.getValue().playerName == null
				|| access.getValue().levels == null || access.getValue().levels.stream().anyMatch(java.util.Objects::isNull)) return false;
		}
		return field.flagOverrides.entrySet().stream().noneMatch(entry -> entry.getKey() == null || entry.getValue() == null);
	}
}

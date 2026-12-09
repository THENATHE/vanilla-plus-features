package com.thenathe.vanillaplus.graves;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;

/**
 * One grave as it is saved: who it belongs to, where it is, and what it holds. The block in the world only marks
 * the spot; the items and experience live here, in the server's saved data.
 *
 * <p>Items are kept as the NBT the item codec wrote, with the data version they were written in, so one item a
 * later game version can't read never makes the rest of the saved graves unreadable.
 *
 * @param slot the inventory slot the item came from (0-35 the main inventory, 36-39 armor, 40 the offhand), or
 *             {@link #NO_SLOT} for the cursor and the crafting grid
 */
public record Grave(int id, UUID owner, String ownerName, Identifier dimension, BlockPos pos, Direction facing,
                    List<StoredItem> items, int experience, long age, int dataVersion) {
    public static final int NO_SLOT = -1;

    public record StoredItem(int slot, CompoundTag item) {
        public static final Codec<StoredItem> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("slot").forGetter(StoredItem::slot),
                CompoundTag.CODEC.fieldOf("item").forGetter(StoredItem::item)
        ).apply(instance, StoredItem::new));
    }

    public static final Codec<Grave> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Grave::id),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(Grave::owner),
            Codec.STRING.fieldOf("owner_name").forGetter(Grave::ownerName),
            Identifier.CODEC.fieldOf("dimension").forGetter(Grave::dimension),
            BlockPos.CODEC.fieldOf("pos").forGetter(Grave::pos),
            Direction.CODEC.fieldOf("facing").forGetter(Grave::facing),
            StoredItem.CODEC.listOf().fieldOf("items").forGetter(Grave::items),
            Codec.INT.fieldOf("experience").forGetter(Grave::experience),
            Codec.LONG.fieldOf("age").forGetter(Grave::age),
            Codec.INT.fieldOf("data_version").forGetter(Grave::dataVersion)
    ).apply(instance, Grave::new));

    public Grave withAge(long newAge) {
        return new Grave(id, owner, ownerName, dimension, pos, facing, items, experience, newAge, dataVersion);
    }

    public int itemCount() {
        return items.size();
    }
}

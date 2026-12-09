package com.thenathe.vanillaplus.petcare;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;

/**
 * A pet that died leaving a collar, waiting at the server for its collar to be used on a respawn anchor. The pet itself is
 * kept here, whole, as the NBT the game saved it with and the data version it was saved in; the collar item only
 * points at it. A collar that is copied or replaced can never bring the pet back twice: using one removes this
 * record first, and a replaced collar's {@code copy} no longer matches.
 *
 * @param copy      which collar is the valid one; raised each time the owner asks for a replacement
 * @param type      the pet's entity type, for messages
 * @param name      the pet's name as it read when it died, for messages
 * @param notified  whether the owner has been told it died (they may have been offline)
 * @param delivered whether its collar is in the world; false while it waits for its offline owner
 */
public record FallenPet(int id, int copy, UUID owner, UUID pet, Identifier type, String name, Identifier dimension,
                        BlockPos pos, long diedAt, int dataVersion, CompoundTag entity, boolean notified, boolean delivered) {
    public static final Codec<FallenPet> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(FallenPet::id),
            Codec.INT.fieldOf("copy").forGetter(FallenPet::copy),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(FallenPet::owner),
            UUIDUtil.CODEC.fieldOf("pet").forGetter(FallenPet::pet),
            Identifier.CODEC.fieldOf("type").forGetter(FallenPet::type),
            Codec.STRING.fieldOf("name").forGetter(FallenPet::name),
            Identifier.CODEC.fieldOf("dimension").forGetter(FallenPet::dimension),
            BlockPos.CODEC.fieldOf("pos").forGetter(FallenPet::pos),
            Codec.LONG.fieldOf("died_at").forGetter(FallenPet::diedAt),
            Codec.INT.fieldOf("data_version").forGetter(FallenPet::dataVersion),
            CompoundTag.CODEC.fieldOf("entity").forGetter(FallenPet::entity),
            Codec.BOOL.optionalFieldOf("notified", true).forGetter(FallenPet::notified),
            Codec.BOOL.optionalFieldOf("delivered", true).forGetter(FallenPet::delivered)
    ).apply(instance, FallenPet::new));

    public FallenPet numbered(int newId, int newCopy) {
        return new FallenPet(newId, newCopy, owner, pet, type, name, dimension, pos, diedAt, dataVersion, entity, notified, delivered);
    }

    public FallenPet withCopy(int newCopy) {
        return new FallenPet(id, newCopy, owner, pet, type, name, dimension, pos, diedAt, dataVersion, entity, notified, delivered);
    }

    public FallenPet told() {
        return new FallenPet(id, copy, owner, pet, type, name, dimension, pos, diedAt, dataVersion, entity, true, delivered);
    }

    public FallenPet handedOver() {
        return new FallenPet(id, copy, owner, pet, type, name, dimension, pos, diedAt, dataVersion, entity, notified, true);
    }
}

package com.thenathe.vanillaplus.petcare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class FallenPetTest {
    @Test
    void survivesSavingAndLoading() {
        CompoundTag entity = new CompoundTag();
        entity.putString("id", "minecraft:wolf");
        entity.putByte("CollarColor", (byte) 11);
        FallenPet fallen = new FallenPet(7, 2, UUID.randomUUID(), UUID.randomUUID(), Identifier.withDefaultNamespace("wolf"),
                "Rex", Identifier.withDefaultNamespace("overworld"), new BlockPos(10, -40, 300), 123_456L, 4800, entity,
                false, false);

        Tag saved = FallenPet.CODEC.encodeStart(NbtOps.INSTANCE, fallen).getOrThrow();
        assertEquals(fallen, FallenPet.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void handOverAndReplacementOnlyChangeTheirOwnFields() {
        FallenPet fallen = new FallenPet(1, 0, UUID.randomUUID(), UUID.randomUUID(), Identifier.withDefaultNamespace("cat"),
                "Tom", Identifier.withDefaultNamespace("the_nether"), BlockPos.ZERO, 0, 4800, new CompoundTag(), false, false);
        FallenPet later = fallen.told().handedOver().withCopy(3);
        assertTrue(later.notified() && later.delivered());
        assertEquals(3, later.copy());
        assertEquals(fallen.withCopy(3).told().handedOver(), later);
    }

    @Test
    void collarColourComesFromThePet() {
        CompoundTag wolf = new CompoundTag();
        assertEquals(CollarItems.DEFAULT_COLOUR, CollarItems.collarColour(wolf));
        wolf.putByte("CollarColor", (byte) 11);
        assertEquals(0x3C44AA, CollarItems.collarColour(wolf));
    }
}

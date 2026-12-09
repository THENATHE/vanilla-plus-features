package com.thenathe.vanillaplus.petcare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    private static FallenPet died(UUID owner, UUID pet, String name) {
        return new FallenPet(0, 0, owner, pet, Identifier.withDefaultNamespace("wolf"), name,
                Identifier.withDefaultNamespace("overworld"), BlockPos.ZERO, 0, 4800, new CompoundTag(), true, true);
    }

    @Test
    void eachDeathGetsItsOwnNumberAndOneWorkingCollar() {
        FallenPets fallenPets = new FallenPets();
        UUID owner = UUID.randomUUID();
        FallenPet rex = fallenPets.recordDeath(died(owner, UUID.randomUUID(), "Rex"));
        FallenPet tom = fallenPets.recordDeath(died(owner, UUID.randomUUID(), "Tom"));
        assertNotEquals(rex.id(), tom.id());
        assertEquals(1, rex.copy());
        assertEquals(1, tom.copy());
        assertEquals(2, fallenPets.ownedBy(owner).size());
    }

    @Test
    void aPetThatDiesTwiceKeepsOneRecordAndOnlyTheNewestCollarWorks() {
        FallenPets fallenPets = new FallenPets();
        UUID pet = UUID.randomUUID();
        FallenPet first = fallenPets.recordDeath(died(UUID.randomUUID(), pet, "Rex"));
        FallenPet second = fallenPets.recordDeath(died(UUID.randomUUID(), pet, "Rex"));

        assertEquals(first.id(), second.id());
        assertEquals(first.copy() + 1, second.copy(), "the first collar's copy no longer matches, so it is refused");
        assertEquals(1, fallenPets.all().size());
        assertEquals(second, fallenPets.forPet(pet));
        assertTrue(fallenPets.ownedBy(first.owner()).isEmpty(), "the older death no longer counts for anyone");
    }

    @Test
    void aPetBroughtBackAndDyingAgainGetsAFreshCollar() {
        FallenPets fallenPets = new FallenPets();
        UUID pet = UUID.randomUUID();
        FallenPet first = fallenPets.recordDeath(died(UUID.randomUUID(), pet, "Rex"));
        assertTrue(fallenPets.remove(first));
        assertFalse(fallenPets.remove(first), "a record is removed only once, so a pet comes back only once");
        assertNull(fallenPets.forPet(pet));

        FallenPet again = fallenPets.recordDeath(died(first.owner(), pet, "Rex"));
        assertNotEquals(first.id(), again.id(), "the old collar points at a record that is gone");
        assertEquals(1, again.copy());
        assertEquals(again, fallenPets.get(again.id()));
    }

    @Test
    void recordsFoundByPetAfterSavingAndLoading() {
        FallenPets fallenPets = new FallenPets();
        UUID pet = UUID.randomUUID();
        FallenPet first = fallenPets.recordDeath(died(UUID.randomUUID(), pet, "Rex"));

        Tag saved = FallenPets.CODEC.encodeStart(NbtOps.INSTANCE, fallenPets).getOrThrow();
        FallenPets loaded = FallenPets.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(first, loaded.forPet(pet));
        FallenPet second = loaded.recordDeath(died(first.owner(), pet, "Rex"));
        assertEquals(first.id(), second.id());
        FallenPet other = loaded.recordDeath(died(first.owner(), UUID.randomUUID(), "Tom"));
        assertTrue(other.id() > first.id(), "numbers keep counting after loading");
    }
}

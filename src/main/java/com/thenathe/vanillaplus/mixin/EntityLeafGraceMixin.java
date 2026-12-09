package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.leaves.LeafGrace;
import com.thenathe.vanillaplus.leaves.RideThroughLeaves;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
abstract class EntityLeafGraceMixin implements LeafGrace {
    @Unique
    private int vanillaPlus$lastSteeredTick = RideThroughLeaves.neverSteered();

    @Override
    public int vanillaPlus$lastSteeredTick() {
        return vanillaPlus$lastSteeredTick;
    }

    @Override
    public void vanillaPlus$setLastSteeredTick(int tick) {
        vanillaPlus$lastSteeredTick = tick;
    }
}

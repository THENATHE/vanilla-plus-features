package com.thenathe.vanillaplus.mixin.outposts;

import net.minecraft.world.entity.monster.PatrollingMonster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PatrollingMonster.class)
public interface PatrollingMonsterAccessor {
    @Invoker("isPatrolling")
    boolean vanillaPlus$isPatrolling();
}

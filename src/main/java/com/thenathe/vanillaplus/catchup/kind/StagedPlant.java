package com.thenathe.vanillaplus.catchup.kind;

import com.thenathe.vanillaplus.catchup.RandomTicks;
import com.thenathe.vanillaplus.catchup.Window;
import com.thenathe.vanillaplus.catchup.model.StagedGrowth;
import net.minecraft.core.BlockPos;

/** A plant that gains ages one at a time with a fixed chance per random tick. */
abstract class StagedPlant implements BlockKind {
    /** The age the plant reaches over the window, from {@code age} towards {@code maxAge}. */
    static int grownAge(Window window, BlockPos pos, int age, int maxAge, double chance) {
        if (age >= maxAge || !(chance > 0)) {
            return age;
        }
        StagedGrowth growth = new StagedGrowth(age, maxAge, chance);
        RandomTicks.run(growth, window.draws(), window.growthRate(pos), window.generator());
        return growth.age();
    }
}

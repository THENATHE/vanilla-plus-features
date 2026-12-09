package com.thenathe.vanillaplus.mixin.catchup;

import com.thenathe.vanillaplus.catchup.CatchUp;
import com.thenathe.vanillaplus.catchup.CatchUpMob;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Time keeps passing: an animal's last tick, kept and saved so it can grow up for the time it was away. */
@Mixin(AgeableMob.class)
abstract class AgeableMobCatchUpMixin implements CatchUpMob {
    @Unique
    private long vanillaPlus$lastTicked = NO_STAMP;
    @Unique
    private long vanillaPlus$owed;

    @Override
    public long vanillaPlus$lastTicked() {
        return vanillaPlus$lastTicked;
    }

    @Override
    public void vanillaPlus$setLastTicked(long clock) {
        vanillaPlus$lastTicked = clock;
    }

    @Override
    public long vanillaPlus$owed() {
        return vanillaPlus$owed;
    }

    @Override
    public void vanillaPlus$setOwed(long ticks) {
        vanillaPlus$owed = ticks;
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void vanillaPlus$noteTick(CallbackInfo callback) {
        CatchUp.mobTicked((AgeableMob) (Object) this);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void vanillaPlus$saveStamp(ValueOutput output, CallbackInfo callback) {
        if (vanillaPlus$lastTicked != NO_STAMP) {
            output.putLong(SAVE_KEY, vanillaPlus$lastTicked - vanillaPlus$owed);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void vanillaPlus$readStamp(ValueInput input, CallbackInfo callback) {
        vanillaPlus$lastTicked = input.getLongOr(SAVE_KEY, NO_STAMP);
        vanillaPlus$owed = 0;
    }
}

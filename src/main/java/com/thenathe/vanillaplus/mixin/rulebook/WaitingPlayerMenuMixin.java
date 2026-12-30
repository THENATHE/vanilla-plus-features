package com.thenathe.vanillaplus.mixin.rulebook;

import com.thenathe.vanillaplus.rulebook.RuleBook;
import com.thenathe.vanillaplus.rulebook.RuleBookMenu;
import java.util.OptionalInt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nothing but the rule book opens for a player who still has to answer it, whichever mod or packet asks. */
@Mixin(ServerPlayer.class)
public abstract class WaitingPlayerMenuMixin {
    @Inject(method = "openMenu", at = @At("HEAD"), cancellable = true)
    private void vanillaPlus$onlyTheRuleBook(MenuProvider provider, CallbackInfoReturnable<OptionalInt> callback) {
        if (!(provider instanceof RuleBookMenu.Provider) && RuleBook.blocksActions((ServerPlayer) (Object) this)) {
            callback.setReturnValue(OptionalInt.empty());
        }
    }
}

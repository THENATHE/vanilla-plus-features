package com.thenathe.vanillaplus.mixin.protection;

import com.thenathe.vanillaplus.shop.ShopService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Mixin(SignBlockEntity.class)
public abstract class SignBlockEntityMixin {
    @Inject(method = "updateSignText", at = @At("HEAD"), cancellable = true)
    private void preciousStones$shopText(Player player, net.minecraft.world.level.block.entity.SignTextSlot slot, List<FilteredText> lines, CallbackInfo ci) {
        SignBlockEntity sign = (SignBlockEntity) (Object) this;
        if (!(player instanceof ServerPlayer sp)) return;
        // Mirror vanilla authorization before interpreting any text. Rejected packets can never mint a server shop.
        if (sign.isWaxed() || !sp.getUUID().equals(sign.getPlayerWhoMayEdit())
            || sign.getLevel() != sp.level() || sign.playerIsTooFarAwayToEdit(sp.getUUID()) || lines.size() != 4) return;
        if (ShopService.updateSign(sp, sign, slot == net.minecraft.world.level.block.entity.SignTextSlot.FRONT, lines.stream().map(FilteredText::filteredOrEmpty).toList())) {
            sign.setAllowedPlayerEditor(null);
            sp.level().sendBlockUpdated(sign.getBlockPos(), sign.getBlockState(), sign.getBlockState(), 3);
            ci.cancel();
        }
    }
}

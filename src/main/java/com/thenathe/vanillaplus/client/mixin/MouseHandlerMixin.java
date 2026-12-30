package com.thenathe.vanillaplus.client.mixin;

import com.thenathe.vanillaplus.client.portable.KeptPointer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the pointer back where it was when closing an opened item leads back to the screen before it. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private double xpos;
    @Shadow private double ypos;
    @Shadow private boolean mouseGrabbed;

    @Inject(method = "grabMouse", at = @At("HEAD"))
    private void vanillaPlus$rememberPointer(CallbackInfo callback) {
        if (!mouseGrabbed) {
            KeptPointer.beforeGrab(xpos, ypos);
        }
    }

    @Inject(method = "releaseMouse", at = @At(value = "FIELD", target = "Lnet/minecraft/client/MouseHandler;ypos:D",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void vanillaPlus$restorePointer(CallbackInfo callback) {
        double[] position = KeptPointer.takeFor(minecraft.gui.screen());
        if (position != null) {
            xpos = position[0];
            ypos = position[1];
        }
    }
}

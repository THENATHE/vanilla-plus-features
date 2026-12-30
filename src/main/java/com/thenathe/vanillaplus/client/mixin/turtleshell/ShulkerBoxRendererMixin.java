package com.thenathe.vanillaplus.client.mixin.turtleshell;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thenathe.vanillaplus.features.TurtleShellBox;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.ShulkerBoxRenderer;
import net.minecraft.client.renderer.blockentity.state.ShulkerBoxRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws a placed Turtle Shell Box with the texture its item has in the resource pack. */
@Mixin(ShulkerBoxRenderer.class)
public abstract class ShulkerBoxRendererMixin {
    @Unique
    private static final RenderStateDataKey<Boolean> TURTLE_SHELL = RenderStateDataKey.create(() -> "Vanilla+ Turtle Shell Box");
    @Unique
    private static final SpriteId TURTLE_SHELL_SPRITE =
            Sheets.SHULKER_MAPPER.apply(Identifier.fromNamespaceAndPath("vanilla_plus_features", "turtle_shell_box"));

    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/ShulkerBoxBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/ShulkerBoxRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
            at = @At("TAIL"))
    private void vanillaPlus$noteTurtleShell(ShulkerBoxBlockEntity blockEntity, ShulkerBoxRenderState state, float partialTicks,
            Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress, CallbackInfo callback) {
        state.setData(TURTLE_SHELL, TurtleShellBox.isTurtleShellBox(blockEntity));
    }

    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/ShulkerBoxRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/Sheets;getShulkerBoxSprite(Lnet/minecraft/world/item/DyeColor;)Lnet/minecraft/client/resources/model/sprite/SpriteId;"))
    private SpriteId vanillaPlus$turtleShellTexture(DyeColor color, Operation<SpriteId> original, @Local(argsOnly = true) ShulkerBoxRenderState state) {
        return state.getDataOrDefault(TURTLE_SHELL, false) ? TURTLE_SHELL_SPRITE : original.call(color);
    }
}

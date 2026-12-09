package com.thenathe.vanillaplus.client.bars;

import com.thenathe.vanillaplus.client.ClientConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.StatusBarHeightProvider;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.player.Player;

/**
 * Riding keeps your bars: on a mount with hearts, the food bar stays on the base line and the mount's hearts move
 * above it (and above the air and toughness bars), instead of taking the food bar's place. The experience or
 * locator bar also stays while riding, giving way to the jump bar only while a jump charges or cools down.
 *
 * <p>Vanilla is told the mount has no hearts while it lays out the player's own bars, so it draws food and air
 * exactly as on foot, and anything another mod draws with the food bar still shows.
 */
public final class RidingBars {
    public static final Identifier MOUNT_HEALTH = Identifier.fromNamespaceAndPath("vanilla_plus_features", "riding_mount_health");

    /** Vanilla never shows more than thirty mount hearts. */
    private static final int MAX_MOUNT_HEARTS = 30;

    private RidingBars() {
    }

    public static void register() {
        HudStatusBarHeightRegistry.replaceRight(VanillaHudElements.MOUNT_HEALTH, vanilla -> player -> active(player) ? 0 : vanilla.getStatusBarHeight(player));
        HudStatusBarHeightRegistry.replaceRight(VanillaHudElements.FOOD_BAR,
                vanilla -> player -> active(player) ? CompactBars.ROW_HEIGHT : vanilla.getStatusBarHeight(player));
        // A replaced provider tells Fabric not to shift vanilla's air bubbles to its own idea of where they go:
        // with the mount's hearts hidden from vanilla, vanilla already draws them in the right place.
        HudStatusBarHeightRegistry.replaceRight(VanillaHudElements.AIR_BAR, vanilla -> new StatusBarHeightProvider() {
            @Override
            public int getStatusBarHeight(Player player) {
                return vanilla.getStatusBarHeight(player);
            }
        });
        HudStatusBarHeightRegistry.addRight(MOUNT_HEALTH, player -> active(player) ? mountRows() * CompactBars.ROW_HEIGHT : 0);
        HudElementRegistry.attachElementAfter(CompactBars.TOUGHNESS_BAR, MOUNT_HEALTH, RidingBars::extractMountHealth);
        HudElementRegistry.replaceElement(VanillaHudElements.MOUNT_HEALTH, vanilla -> new HudElement() {
            @Override
            public void extractRenderState(GuiGraphicsExtractor graphics) {
                Player player = Minecraft.getInstance().player;
                if (player == null || !active(player)) {
                    vanilla.extractRenderState(graphics);
                }
            }
        });
    }

    /**
     * Whether the player's bars are laid out as on foot. Only when the player's own bars show at all; in creative
     * the mount's hearts keep vanilla's place.
     */
    public static boolean active(Player player) {
        Minecraft minecraft = Minecraft.getInstance();
        return ClientConfig.get().ridingKeepsBars && minecraft.gameMode != null && minecraft.gameMode.canHurtPlayer()
                && mountWithHearts(player) != null;
    }

    /** The jump bar replaces the experience bar only while a jump is charging or cooling down. */
    public static boolean keepsExperienceBar(LocalPlayer player) {
        PlayerRideableJumping jumpable = player.jumpableVehicle();
        return ClientConfig.get().ridingKeepsBars && player.getJumpRidingScale() <= 0.0F
                && (jumpable == null || jumpable.getJumpCooldown() <= 0);
    }

    private static LivingEntity mountWithHearts(Player player) {
        return player.getVehicle() instanceof LivingEntity mount && mount.showVehicleHealth() ? mount : null;
    }

    private static int mountHearts(LivingEntity mount) {
        return Math.min((int) (mount.getMaxHealth() + 0.5F) / 2, MAX_MOUNT_HEARTS);
    }

    private static int mountRows() {
        Player player = Minecraft.getInstance().player;
        LivingEntity mount = player == null ? null : mountWithHearts(player);
        if (mount == null) {
            return 0;
        }
        if (compactMountHearts()) {
            return 1;
        }
        return Math.ceilDiv(mountHearts(mount), CompactBars.ICONS_PER_ROW);
    }

    private static boolean compactMountHearts() {
        ClientConfig config = ClientConfig.get();
        return config.compactBars && config.compactHealth;
    }

    private static void extractMountHealth(GuiGraphicsExtractor graphics) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !active(player)) {
            return;
        }
        LivingEntity mount = mountWithHearts(player);
        int hearts = mountHearts(mount);
        int health = (int) Math.ceil(mount.getHealth());
        int xRight = graphics.guiWidth() / 2 + 91;
        int top = graphics.guiHeight() - HudStatusBarHeightRegistry.getHeight(MOUNT_HEALTH);
        int bottomRowY = top + (mountRows() - 1) * CompactBars.ROW_HEIGHT;
        if (compactMountHearts()) {
            extractLayeredRow(graphics, xRight, bottomRowY, Math.min(hearts, CompactBars.ICONS_PER_ROW), health);
            return;
        }
        // As vanilla: rows of ten from the bottom up, each row holding twenty points.
        int y = bottomRowY;
        for (int rowStart = 0; hearts > 0; rowStart += 2 * CompactBars.ICONS_PER_ROW) {
            int rowHearts = Math.min(hearts, CompactBars.ICONS_PER_ROW);
            hearts -= rowHearts;
            for (int column = 0; column < rowHearts; column++) {
                int x = xRight - column * CompactBars.ICON_SPACING - CompactBars.ICON_SIZE;
                int point = column * 2 + 1 + rowStart;
                graphics.blitSprite(GuiPipeline.TEXTURED, HeartSprites.vehicleContainer(), x, y, CompactBars.ICON_SIZE, CompactBars.ICON_SIZE);
                if (point <= health) {
                    graphics.blitSprite(GuiPipeline.TEXTURED, HeartSprites.heart(HeartSprites.Kind.VEHICLE, false, point == health),
                            x, y, CompactBars.ICON_SIZE, CompactBars.ICON_SIZE);
                }
            }
            y -= CompactBars.ROW_HEIGHT;
        }
    }

    /** One row of mount hearts, the second and third twenty points layered over the first. */
    private static void extractLayeredRow(GuiGraphicsExtractor graphics, int xRight, int y, int hearts, int health) {
        Layers layers = Layers.of(health);
        int colour = ClientConfig.get().layerColour;
        int size = CompactBars.ICON_SIZE;
        for (int column = 0; column < hearts; column++) {
            int x = xRight - column * CompactBars.ICON_SPACING - size;
            int point = column * 2 + 1;
            graphics.blitSprite(GuiPipeline.TEXTURED, HeartSprites.vehicleContainer(), x, y, size, size);
            if (layers.layer() == 1) {
                graphics.blitSprite(GuiPipeline.TEXTURED, HeartSprites.heart(HeartSprites.Kind.VEHICLE, false, false), x, y, size, size);
            } else if (layers.hasLayerBelow()) {
                graphics.blitSprite(GuiPipeline.TEXTURED, CompactBars.LAYER_HEART_FULL, x, y, size, size, LayerColours.below(colour));
            }
            if (point > layers.onTop()) {
                continue;
            }
            boolean half = point == layers.onTop();
            if (layers.layer() == 0) {
                graphics.blitSprite(GuiPipeline.TEXTURED, HeartSprites.heart(HeartSprites.Kind.VEHICLE, false, half), x, y, size, size);
            } else {
                graphics.blitSprite(GuiPipeline.TEXTURED, half ? CompactBars.LAYER_HEART_HALF : CompactBars.LAYER_HEART_FULL,
                        x, y, size, size, LayerColours.top(colour));
            }
        }
        CompactBars.extractCounter(graphics, layers, xRight, y, true);
    }
}

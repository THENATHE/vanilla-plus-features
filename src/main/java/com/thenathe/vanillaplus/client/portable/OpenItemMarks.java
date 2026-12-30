package com.thenathe.vanillaplus.client.portable;

import com.thenathe.vanillaplus.client.ClientConfig;
import com.thenathe.vanillaplus.client.mixin.AbstractContainerScreenAccessor;
import com.thenathe.vanillaplus.network.OpenedItemPayload;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;

/**
 * The screen of a box, ender chest or crafting station opened from an item: a Close button below it, and the item itself greyed out
 * in its slot. Both are only looks; the server decides everything, and closing works exactly as Escape does.
 *
 * <p>The server names the screen and the slots right after opening it ({@link OpenedItemPayload}); the marks are
 * forgotten as soon as that screen is no longer the one showing.
 */
public final class OpenItemMarks {
    /** A light grey wash over the item, enough to read as "in use" while the item stays recognisable. */
    private static final int OVERLAY_COLOUR = 0xA88B8B8B;
    private static final int BUTTON_WIDTH = 60;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;
    private static final int NONE = -1;

    private static int containerId = NONE;
    private static Set<Integer> slots = Set.of();

    private OpenItemMarks() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(OpenedItemPayload.TYPE, (payload, context) ->
                received(context.client(), payload.containerId(), payload.slots()));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> addCloseButton(screen));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (containerId == NONE) {
                return;
            }
            AbstractContainerScreen<?> screen = markedScreen(client.gui.screen());
            if (screen == null) {
                forget();
            } else {
                followScreen(screen);
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> forget());
    }

    private static void received(Minecraft client, int id, List<Integer> openSlots) {
        containerId = id;
        slots = Set.copyOf(openSlots);
        addCloseButton(client.gui.screen());
    }

    private static void forget() {
        containerId = NONE;
        slots = Set.of();
    }

    /** Whether an opened item's screen is showing, or was until this tick. */
    static boolean isShown() {
        return containerId != NONE;
    }

    private static AbstractContainerScreen<?> markedScreen(Screen screen) {
        if (screen instanceof AbstractContainerScreen<?> containerScreen && containerId != NONE
                && containerScreen.getMenu().containerId == containerId) {
            return containerScreen;
        }
        return null;
    }

    /** Whether {@code slot} holds the item whose screen is open, and should be drawn greyed out. */
    public static boolean isGreyed(Slot slot) {
        if (containerId == NONE || !ClientConfig.get().openItemOverlay || !slots.contains(slot.index)) {
            return false;
        }
        AbstractContainerScreen<?> screen = markedScreen(Minecraft.getInstance().gui.screen());
        return screen != null && slot.index < screen.getMenu().slots.size() && screen.getMenu().slots.get(slot.index) == slot;
    }

    public static int overlayColour() {
        return OVERLAY_COLOUR;
    }

    /** Adds the Close button once per layout of the screen. */
    private static void addCloseButton(Screen screen) {
        AbstractContainerScreen<?> containerScreen = markedScreen(screen);
        if (containerScreen == null || !ClientConfig.get().closeButton) {
            return;
        }
        List<AbstractWidget> widgets = Screens.getWidgets(containerScreen);
        if (widgets.stream().anyMatch(CloseButton.class::isInstance)) {
            return;
        }
        ScreenPosition position = buttonPosition(containerScreen);
        if (position != null) {
            widgets.add(new CloseButton(position.x(), position.y(), containerScreen));
        }
    }

    /** The recipe book moves a crafting screen aside; the Close button goes with it. */
    private static void followScreen(AbstractContainerScreen<?> screen) {
        for (AbstractWidget widget : Screens.getWidgets(screen)) {
            if (widget instanceof CloseButton) {
                ScreenPosition position = buttonPosition(screen);
                if (position != null) {
                    widget.setPosition(position.x(), position.y());
                }
                return;
            }
        }
    }

    /** Below the screen, or beside it if the window is too short; null if there is no room. */
    private static ScreenPosition buttonPosition(AbstractContainerScreen<?> containerScreen) {
        AbstractContainerScreenAccessor layout = (AbstractContainerScreenAccessor) containerScreen;
        int left = layout.vanillaPlus$leftPos();
        int top = layout.vanillaPlus$topPos();
        int right = left + layout.vanillaPlus$imageWidth();
        int bottom = top + layout.vanillaPlus$imageHeight();
        int x;
        int y;
        if (bottom + BUTTON_GAP + BUTTON_HEIGHT <= containerScreen.height) {
            x = (left + right - BUTTON_WIDTH) / 2;
            y = bottom + BUTTON_GAP;
        } else if (right + BUTTON_GAP + BUTTON_WIDTH <= containerScreen.width) {
            x = right + BUTTON_GAP;
            y = bottom - BUTTON_HEIGHT;
        } else if (left - BUTTON_GAP - BUTTON_WIDTH >= 0) {
            x = left - BUTTON_GAP - BUTTON_WIDTH;
            y = bottom - BUTTON_HEIGHT;
        } else {
            // No room anywhere outside the screen; Escape still closes it.
            return null;
        }
        return new ScreenPosition(x, y);
    }

    private static final class CloseButton extends Button.Plain {
        private CloseButton(int x, int y, Screen screen) {
            super(x, y, BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("vanilla_plus_features.button.close"),
                    button -> screen.onClose(), Button.DEFAULT_NARRATION);
        }
    }
}

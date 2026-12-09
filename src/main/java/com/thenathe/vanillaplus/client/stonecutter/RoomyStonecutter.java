package com.thenathe.vanillaplus.client.stonecutter;

import com.thenathe.vanillaplus.client.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A roomier stonecutter screen: more recipe columns when the window allows, the last recipe chosen for an item
 * chosen again when that item goes back in, and vanilla's "Repeat Recipe" key refilling the input.
 */
public final class RoomyStonecutter {
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("textures/gui/container/stonecutter.png");
    private static final int TEXTURE_SIZE = 256;
    private static final int VANILLA_HEIGHT = 166;
    /** The background is cut into the recipe half above this row and the inventory half below it. */
    private static final int INVENTORY_TOP = 76;
    /** A column of the recipe panel's own background, repeated once for each extra column. */
    private static final int PANEL_COLUMN_X = 100;
    private static final int PANEL_END_X = 116;
    /** The frame's side edges, and a strip of plain background next to them, in the inventory half. */
    private static final int EDGE_WIDTH = 4;
    private static final int FILLER_X = 4;
    private static final int FILLER_WIDTH = 3;

    private static Item rememberedInput;
    private static int rememberedRecipe = -1;

    private RoomyStonecutter() {
    }

    public static boolean wider() {
        return ClientConfig.get().roomyStonecutter;
    }

    public static int columns(int screenWidth) {
        return wider() ? StonecutterLayout.columns(screenWidth) : StonecutterLayout.VANILLA_COLUMNS;
    }

    /** Draws vanilla's background widened by {@code extra}: more recipe panel, inventory kept in the middle. */
    public static void extractBackground(GuiGraphicsExtractor graphics, int left, int top, int extra) {
        int width = StonecutterLayout.VANILLA_WIDTH + extra;
        int inventoryHeight = VANILLA_HEIGHT - INVENTORY_TOP;
        // The recipe half: everything up to the last panel column, the panel column repeated, then the rest.
        piece(graphics, left, top, PANEL_END_X, INVENTORY_TOP, 0, 0);
        for (int x = 0; x < extra; x += StonecutterLayout.COLUMN_WIDTH) {
            piece(graphics, left + PANEL_END_X + x, top, StonecutterLayout.COLUMN_WIDTH, INVENTORY_TOP, PANEL_COLUMN_X, 0);
        }
        piece(graphics, left + PANEL_END_X + extra, top, StonecutterLayout.VANILLA_WIDTH - PANEL_END_X, INVENTORY_TOP, PANEL_END_X, 0);
        // The inventory half: vanilla's centred, plain background stretched to both edges, then the edges.
        int inventoryTop = top + INVENTORY_TOP;
        piece(graphics, left + extra / 2, inventoryTop, StonecutterLayout.VANILLA_WIDTH, inventoryHeight, 0, INVENTORY_TOP);
        stretch(graphics, left + EDGE_WIDTH, inventoryTop, extra / 2, inventoryHeight);
        stretch(graphics, left + extra / 2 + StonecutterLayout.VANILLA_WIDTH - EDGE_WIDTH, inventoryTop,
                width - EDGE_WIDTH - (extra / 2 + StonecutterLayout.VANILLA_WIDTH - EDGE_WIDTH), inventoryHeight);
        piece(graphics, left, inventoryTop, EDGE_WIDTH, inventoryHeight, 0, INVENTORY_TOP);
        piece(graphics, left + width - EDGE_WIDTH, inventoryTop, EDGE_WIDTH, inventoryHeight,
                StonecutterLayout.VANILLA_WIDTH - EDGE_WIDTH, INVENTORY_TOP);
    }

    private static void piece(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int u, int v) {
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, x, y, u, v, width, height, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    private static void stretch(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        if (width > 0) {
            graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, x, y, FILLER_X, INVENTORY_TOP, width, height, FILLER_WIDTH, height,
                    TEXTURE_SIZE, TEXTURE_SIZE);
        }
    }

    // Remembering the recipe

    /** Called whenever the stonecutter's contents change. */
    public static void containerChanged(StonecutterMenu menu) {
        if (!ClientConfig.get().rememberStonecutterRecipe) {
            return;
        }
        ItemStack input = menu.getInputItem();
        int selected = menu.getSelectedRecipeIndex();
        if (input.isEmpty()) {
            return;
        }
        if (selected >= 0) {
            rememberedInput = input.getItem();
            rememberedRecipe = selected;
            return;
        }
        if (input.getItem() == rememberedInput && rememberedRecipe < menu.getVisibleRecipes().size()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.gameMode != null && menu.clickMenuButton(minecraft.player, rememberedRecipe)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, rememberedRecipe);
            }
        }
    }

    // Refilling

    /**
     * Moves one more of the input item from the inventory into the input slot, or a whole stack with Shift. With
     * the input empty, the last item cut is used. Returns false when there is nothing to move.
     */
    public static boolean refill(StonecutterMenu menu, boolean wholeStack) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!ClientConfig.get().stonecutterRefill || player == null || minecraft.gameMode == null || !menu.getCarried().isEmpty()) {
            return false;
        }
        Slot inputSlot = menu.getSlot(StonecutterMenu.INPUT_SLOT);
        ItemStack input = inputSlot.getItem();
        if (!input.isEmpty() && input.getCount() >= input.getMaxStackSize()) {
            return false;
        }
        int source = sourceSlot(menu, input);
        if (source < 0) {
            return false;
        }
        if (wholeStack) {
            minecraft.gameMode.handleContainerInput(menu.containerId, source, 0, ContainerInput.QUICK_MOVE, player);
        } else {
            // Pick the stack up, drop one into the input with a right click, and put the rest back.
            minecraft.gameMode.handleContainerInput(menu.containerId, source, 0, ContainerInput.PICKUP, player);
            minecraft.gameMode.handleContainerInput(menu.containerId, StonecutterMenu.INPUT_SLOT, 1, ContainerInput.PICKUP, player);
            minecraft.gameMode.handleContainerInput(menu.containerId, source, 0, ContainerInput.PICKUP, player);
        }
        return true;
    }

    private static int sourceSlot(StonecutterMenu menu, ItemStack input) {
        for (Slot slot : menu.slots) {
            if (!(slot.container instanceof Inventory)) {
                continue;
            }
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) {
                continue;
            }
            boolean matches = input.isEmpty() ? stack.getItem() == rememberedInput : ItemStack.isSameItemSameComponents(stack, input);
            if (matches) {
                return slot.index;
            }
        }
        return -1;
    }
}

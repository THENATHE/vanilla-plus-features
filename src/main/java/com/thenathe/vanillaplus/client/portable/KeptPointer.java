package com.thenathe.vanillaplus.client.portable;

import com.thenathe.vanillaplus.client.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Util;

/**
 * Keeps the mouse pointer in place on the way back from an opened item to the chest, box or inventory it was opened
 * from. The client closes the item's screen before the server can answer with the one before it, and the game puts the
 * pointer in the middle of the window whenever a screen opens from the game itself.
 */
public final class KeptPointer {
    /** How long the way back may take; a screen the player opens later starts in the middle as usual. */
    private static final long LIFETIME_MILLIS = 1000;

    private static double x;
    private static double y;
    private static long keptAt;
    private static boolean kept;
    private static boolean returningToInventory;

    private KeptPointer() {
    }

    /** The game is about to take the mouse because its last screen closed. */
    public static void beforeGrab(double pointerX, double pointerY) {
        kept = ClientConfig.get().keepPointer && OpenItemMarks.isShown();
        x = pointerX;
        y = pointerY;
        keptAt = Util.getMillis();
    }

    /** Where to put the pointer for the screen that just opened, or null for the middle. */
    public static double[] takeFor(Screen screen) {
        boolean wasKept = kept && Util.getMillis() - keptAt <= LIFETIME_MILLIS;
        kept = false;
        return wasKept && isWayBack(screen) ? new double[] {x, y} : null;
    }

    /** Runs {@code openInventory}, which goes back to the inventory screen after an opened item closed. */
    public static void whileReturning(Runnable openInventory) {
        returningToInventory = true;
        try {
            openInventory.run();
        } finally {
            returningToInventory = false;
        }
    }

    /** Screens the server opens have a container of their own; the inventory only counts when the server sent us back. */
    private static boolean isWayBack(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> container && (returningToInventory
                || container.getMenu() != Minecraft.getInstance().player.inventoryMenu && container.getMenu().containerId != 0);
    }
}

package com.thenathe.vanillaplus.rulebook;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * The rule book in vanilla's lectern screen, with no lectern behind it. Vanilla has a second way to show a book, from
 * the player's hand, but only a lectern's screen tells the server when it is closed, which decides when a player who
 * hasn't answered sees the book again.
 */
public final class RuleBookMenu extends LecternMenu {
    /** The page counter's slot in the menu's data. */
    private static final int PAGE = 0;

    private final int lastPage;
    private final boolean asking;

    private RuleBookMenu(int containerId, ItemStack book, int pages, boolean asking) {
        super(containerId, new SimpleContainer(book), new SimpleContainerData(1));
        this.lastPage = pages - 1;
        this.asking = asking;
    }

    /** Opens the book, with the accept and decline page if {@code asking}. */
    public record Provider(ItemStack book, boolean asking) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return book.getHoverName();
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
            WrittenBookContent content = book.getOrDefault(DataComponents.WRITTEN_BOOK_CONTENT,
                    WrittenBookContent.EMPTY);
            return new RuleBookMenu(containerId, book.copy(), content.pages().size(), asking);
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId == BUTTON_TAKE_BOOK) {
            if (asking) {
                setData(PAGE, lastPage);
            } else if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.closeContainer();
                serverPlayer.sendSystemMessage(RuleBook.giveCopy(serverPlayer).message());
            }
            return true;
        }
        int target = switch (buttonId) {
            case BUTTON_PREV_PAGE -> getPage() - 1;
            case BUTTON_NEXT_PAGE -> getPage() + 1;
            default -> buttonId - BUTTON_PAGE_JUMP_RANGE_START;
        };
        setData(PAGE, Math.clamp(target, 0, lastPage));
        return true;
    }

    /** Nothing in this menu can be moved; the book in it only exists on the screen. */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive();
    }
}

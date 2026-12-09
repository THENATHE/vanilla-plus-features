package com.thenathe.vanillaplus.villagerinventory;

import com.thenathe.vanillaplus.mixin.villagerinventory.VillagerFoodAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.food.VillagerFood;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** The item in the ninth slot: a glass pane named for the villager's breeding readiness, with the numbers below. */
final class VillagerInfo {
    private final AbstractVillager villager;
    private Snapshot shown;
    private ItemStack item = ItemStack.EMPTY;

    /** Everything the item shows; it is rebuilt only when one of these changes. */
    private record Snapshot(BreedingReadiness readiness, int foodPoints, int tradingExperience, boolean trades) {
    }

    VillagerInfo(AbstractVillager villager) {
        this.villager = villager;
    }

    ItemStack item() {
        Snapshot now = snapshot();
        if (!now.equals(shown)) {
            shown = now;
            item = build(now);
        }
        return item;
    }

    private Snapshot snapshot() {
        if (!(villager instanceof Villager professional)) {
            return new Snapshot(BreedingReadiness.NEVER, 0, 0, false);
        }
        int food = ((VillagerFoodAccessor) professional).vanillaPlus$foodLevel() + carriedFoodPoints(professional.getInventory());
        var profession = professional.getVillagerData().profession();
        boolean trades = !profession.is(VillagerProfession.NONE) && !profession.is(VillagerProfession.NITWIT);
        return new Snapshot(BreedingReadiness.of(food, professional.getAge(), professional.isSleeping()), food,
                professional.getVillagerXp(), trades);
    }

    /** The same count vanilla's breeding check makes of the food a villager carries. */
    static int carriedFoodPoints(SimpleContainer inventory) {
        int points = 0;
        for (ItemStack stack : inventory.getItems()) {
            VillagerFood food = stack.get(DataComponents.VILLAGER_FOOD);
            if (food != null) {
                points += stack.getCount() * food.nutrition();
            }
        }
        return points;
    }

    private static ItemStack build(Snapshot snapshot) {
        ItemStack stack = new ItemStack(pane(snapshot.readiness()));
        stack.set(DataComponents.CUSTOM_NAME, headline(snapshot.readiness()).copy().withStyle(style -> style.withItalic(false)));
        List<Component> lines = new ArrayList<>();
        if (snapshot.readiness() != BreedingReadiness.NEVER) {
            lines.add(plain(Component.translatableWithFallback("vanilla_plus_features.villager_inventory.food",
                    "Food for breeding: %s of %s", snapshot.foodPoints(), BreedingReadiness.FOOD_NEEDED)));
            lines.add(plain(Component.translatableWithFallback("vanilla_plus_features.villager_inventory.food_note",
                    "Counts food it has eaten and food it carries")).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (snapshot.trades()) {
            lines.add(plain(Component.translatableWithFallback("vanilla_plus_features.villager_inventory.experience",
                    "Trading experience: %s", snapshot.tradingExperience())));
        }
        stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    private static Item pane(BreedingReadiness readiness) {
        return switch (readiness) {
            case READY, READY_WHEN_AWAKE -> Items.STAINED_GLASS_PANE.pick(DyeColor.LIME);
            case NEEDS_FOOD, RESTING -> Items.STAINED_GLASS_PANE.pick(DyeColor.ORANGE);
            case TOO_YOUNG, NEVER -> Items.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_GRAY);
        };
    }

    private static Component headline(BreedingReadiness readiness) {
        return switch (readiness) {
            case READY -> Component.translatableWithFallback("vanilla_plus_features.villager_inventory.ready", "Ready to breed");
            case READY_WHEN_AWAKE -> Component.translatableWithFallback("vanilla_plus_features.villager_inventory.ready_when_awake",
                    "Ready to breed once awake");
            case RESTING -> Component.translatableWithFallback("vanilla_plus_features.villager_inventory.resting",
                    "Resting after breeding");
            case NEEDS_FOOD -> Component.translatableWithFallback("vanilla_plus_features.villager_inventory.needs_food",
                    "Not enough food to breed");
            case TOO_YOUNG -> Component.translatableWithFallback("vanilla_plus_features.villager_inventory.too_young",
                    "Too young to breed");
            case NEVER -> Component.translatableWithFallback("vanilla_plus_features.villager_inventory.never",
                    "Wandering traders don't breed");
        };
    }

    private static MutableComponent plain(Component text) {
        return text.copy().withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY));
    }
}

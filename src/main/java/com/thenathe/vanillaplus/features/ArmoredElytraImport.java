package com.thenathe.vanillaplus.features;

import com.mojang.serialization.DynamicOps;
import com.thenathe.vanillaplus.config.ServerConfig;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.equipment.Equippable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Turns elytras joined by the Armored Elytra mod (by Dorkix, mod ID {@code armored-elytra}) into this mod's armored
 * chestplates, so a server can switch from that mod to this one without losing anything.
 *
 * <p>Armored Elytra keeps the joined item as an elytra. Every version from 1.0.0 (Minecraft 1.21) to 1.16.0 (26.3)
 * stores the chestplate and the elytra, each exactly as they went into the anvil, under the custom data keys
 * {@code armored_elytra:chestplate} and {@code armored_elytra:elytra}. On the joined item itself it adds the
 * chestplate's enchantments, armor attributes and dye, a name, lore and a custom model, and from 1.13.0 the larger
 * of the two durabilities. Later anvil work and wear also land on the joined item. The import keeps all of that:
 *
 * <ul>
 * <li>The chestplate comes back as stored. The wear the joined item took after joining moves onto it, as the same
 * share of its durability, since flight wears the chestplate here. It never goes below one point left.</li>
 * <li>The elytra comes back exactly as stored; it is what detaching gives back.</li>
 * <li>An enchantment raised or added after joining goes where Armored Elytra's own grindstone would put it: onto the
 * elytra if the elytra already had it at least as high as the chestplate, otherwise onto the chestplate (or onto
 * the elytra if only the elytra can take it).</li>
 * <li>A name the player gave the joined item becomes the chestplate's name. If the chestplate had a name of its
 * own, detaching restores it. Armored Elytra's default name, lore and model are dropped.</li>
 * <li>A higher repair cost from anvil work on the joined item, and custom data other mods added to it, go onto
 * the chestplate.</li>
 * </ul>
 *
 * <p>Items are only converted while Armored Elytra itself is not installed, and only if the setting is on.
 * Anything that can't be read is left exactly as it was.
 */
public final class ArmoredElytraImport {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final String MOD_ID = "armored-elytra";
    private static final String NAMESPACE = "armored_elytra:";
    private static final String CHESTPLATE_KEY = NAMESPACE + "chestplate";
    private static final String ELYTRA_KEY = NAMESPACE + "elytra";
    private static final String DEFAULT_NAME_KEY = "item.armored_elytra.item_name";
    private static final boolean THEIR_MOD_INSTALLED = FabricLoader.getInstance().isModLoaded(MOD_ID);
    private static final AtomicInteger CONVERTED = new AtomicInteger();
    private static final AtomicBoolean WARNED_UNREADABLE = new AtomicBoolean();

    private ArmoredElytraImport() {
    }

    public static void initialize() {
        if (THEIR_MOD_INSTALLED) {
            LOGGER.warn("Armored Elytra ({}) is installed, so its joined elytras are left as they are. To turn them into "
                    + "Vanilla+ Features armored chestplates, stop the server, remove Armored Elytra and start it again.", MOD_ID);
        }
    }

    /** How many items were converted since the last call. */
    public static int takeConvertedCount() {
        return CONVERTED.getAndSet(0);
    }

    /** An elytra holding Armored Elytra's stored chestplate and elytra, while the import may run. */
    static boolean isTheirs(ItemStack stack) {
        if (THEIR_MOD_INSTALLED || !stack.is(Items.ELYTRA) || !ServerConfig.get().importArmoredElytra) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return false;
        }
        CompoundTag tag = data.copyTag();
        return !tag.getCompoundOrEmpty(CHESTPLATE_KEY).isEmpty() && !tag.getCompoundOrEmpty(ELYTRA_KEY).isEmpty();
    }

    /** The armored chestplate for {@code joined}, or {@code joined} itself if its parts can't be read. */
    static ItemStack convert(ItemStack joined, DynamicOps<Tag> ops) {
        CompoundTag data = joined.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        Optional<ItemStack> storedChestplate = ItemStack.CODEC.parse(ops, data.getCompoundOrEmpty(CHESTPLATE_KEY)).result();
        Optional<ItemStack> storedElytra = ItemStack.CODEC.parse(ops, data.getCompoundOrEmpty(ELYTRA_KEY)).result();
        if (storedChestplate.isEmpty() || storedElytra.isEmpty() || !isChestplate(storedChestplate.get())
                || !storedElytra.get().has(DataComponents.GLIDER)) {
            if (WARNED_UNREADABLE.compareAndSet(false, true)) {
                LOGGER.warn("Left an Armored Elytra item unchanged because its stored chestplate or elytra couldn't be read: {}", data);
            }
            return joined;
        }
        ItemStack chestplate = storedChestplate.get().copyWithCount(1);
        ItemStack elytra = storedElytra.get().copyWithCount(1);

        carryWear(joined, chestplate, elytra);
        splitEnchantments(joined, chestplate, elytra);
        carryRepairCost(joined, chestplate, elytra);
        carryOtherCustomData(data, chestplate, elytra);
        Component ownName = carryName(joined, chestplate);

        ItemStack armored = ArmoredElytra.attach(chestplate, elytra, ops);
        if (armored.isEmpty()) {
            return joined;
        }
        if (ownName != null) {
            ArmoredElytra.rememberOwnName(armored, ownName, ops);
        }
        if (CONVERTED.incrementAndGet() == 1) {
            LOGGER.info("Converting Armored Elytra items to armored chestplates as they load (first: {})",
                    chestplate.getItem());
        }
        return armored;
    }

    private static boolean isChestplate(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == EquipmentSlot.CHEST;
    }

    /**
     * Armored Elytra 1.13.0 and later start the joined item from whichever part has more durability, with that
     * part's damage; older versions keep the elytra's. The difference since then is the wear to carry over.
     */
    private static void carryWear(ItemStack joined, ItemStack chestplate, ItemStack elytra) {
        int joinedMaximum = joined.getMaxDamage();
        if (!chestplate.isDamageableItem() || joinedMaximum <= 0) {
            return;
        }
        boolean startedFromChestplate = joinedMaximum == chestplate.getMaxDamage()
                && chestplate.getMaxDamage() > elytra.getMaxDamage() && !elytra.nextDamageWillBreak();
        int damageWhenJoined = startedFromChestplate ? chestplate.getDamageValue() : elytra.getDamageValue();
        int wear = joined.getDamageValue() - damageWhenJoined;
        int damage = chestplate.getDamageValue() + scaledWear(wear, joinedMaximum, chestplate.getMaxDamage());
        chestplate.setDamageValue(Math.clamp(damage, 0, chestplate.getMaxDamage() - 1));
    }

    /** {@code wear} points out of {@code fromMaximum}, as the same share of {@code toMaximum}, rounded. */
    static int scaledWear(int wear, int fromMaximum, int toMaximum) {
        return (int) Math.round((double) wear * toMaximum / fromMaximum);
    }

    private static void splitEnchantments(ItemStack joined, ItemStack chestplate, ItemStack elytra) {
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : joined.getEnchantments().entrySet()) {
            Holder<Enchantment> enchantment = entry.getKey();
            int level = entry.getIntValue();
            int onChestplate = chestplate.getEnchantments().getLevel(enchantment);
            int onElytra = elytra.getEnchantments().getLevel(enchantment);
            if (level <= Math.max(onChestplate, onElytra)) {
                // It came from one of the two parts, which still have it.
                continue;
            }
            boolean elytraOnly = !enchantment.value().isSupportedItem(chestplate) && enchantment.value().isSupportedItem(elytra);
            if (onElytra > 0 && onElytra >= onChestplate || elytraOnly) {
                elytra.enchant(enchantment, level);
            } else {
                chestplate.enchant(enchantment, level);
            }
        }
    }

    private static void carryRepairCost(ItemStack joined, ItemStack chestplate, ItemStack elytra) {
        int joinedCost = joined.getOrDefault(DataComponents.REPAIR_COST, 0);
        if (joinedCost > elytra.getOrDefault(DataComponents.REPAIR_COST, 0)
                && joinedCost > chestplate.getOrDefault(DataComponents.REPAIR_COST, 0)) {
            chestplate.set(DataComponents.REPAIR_COST, joinedCost);
        }
    }

    /** Custom data on the joined item that is neither Armored Elytra's nor the elytra's own goes onto the chestplate. */
    private static void carryOtherCustomData(CompoundTag joinedData, ItemStack chestplate, ItemStack elytra) {
        CompoundTag elytraData = elytra.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag extra = new CompoundTag();
        for (String key : joinedData.keySet()) {
            Tag value = joinedData.get(key);
            if (!key.startsWith(NAMESPACE) && !value.equals(elytraData.get(key))) {
                extra.put(key, value.copy());
            }
        }
        if (!extra.isEmpty()) {
            CustomData.update(DataComponents.CUSTOM_DATA, chestplate, tag -> {
                for (String key : extra.keySet()) {
                    if (!tag.contains(key)) {
                        tag.put(key, extra.get(key));
                    }
                }
            });
        }
    }

    /**
     * Gives the chestplate the name the player gave the joined item, if they gave it one. Returns the chestplate's
     * own name when that replaced it, so detaching can restore it.
     */
    private static Component carryName(ItemStack joined, ItemStack chestplate) {
        Component name = joined.get(DataComponents.CUSTOM_NAME);
        if (name == null || name.getContents() instanceof TranslatableContents translatable
                && translatable.getKey().equals(DEFAULT_NAME_KEY)) {
            return null;
        }
        Component ownName = chestplate.get(DataComponents.CUSTOM_NAME);
        chestplate.set(DataComponents.CUSTOM_NAME, name);
        return ownName;
    }
}

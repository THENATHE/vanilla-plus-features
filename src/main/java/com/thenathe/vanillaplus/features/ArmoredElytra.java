package com.thenathe.vanillaplus.features;

import com.mojang.serialization.DynamicOps;
import com.thenathe.vanillaplus.config.ServerConfig;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

/**
 * A chestplate with an elytra attached. Flight comes from vanilla's {@code glider} component on the chestplate,
 * so players without the mod can fly with it too, and durability works as for an elytra: one point a second of
 * flight, Unbreaking and Mending as on the chestplate, and gliding stops at the last point instead of breaking it.
 *
 * <p>The elytra is stored whole in the chestplate's custom data and given back exactly as it went in. The
 * chestplate's own equippable, item model and lore components are saved alongside it and restored when the two
 * are parted.
 */
public final class ArmoredElytra {
    public static final String DATA_KEY = "vanilla_plus_features:armored_elytra";
    private static final String ELYTRA = "elytra";
    private static final String EQUIPPABLE = "equippable";
    private static final String ITEM_MODEL = "item_model";
    private static final String LORE = "lore";
    /** Only written by the Armored Elytra import, when the joined item's name replaced the chestplate's own. */
    private static final String CUSTOM_NAME = "custom_name";
    private static final Component ATTACHED_LINE = Component.translatableWithFallback(
            "vanilla_plus_features.armored_elytra.lore", "Elytra attached")
            .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false));

    /**
     * Vanilla chestplate materials, as named by their equipment assets. Each has a bundled look with elytra wings
     * ({@code equipment/<material>_armored_elytra}) and an item icon with the wings behind it
     * ({@code items/<material>_armored_elytra}).
     */
    private static final Set<String> MATERIALS = Set.of("leather", "chainmail", "copper", "iron", "gold", "diamond", "netherite");

    /**
     * Whether every client on this server has the bundled assets: true in singleplayer and on LAN worlds (the host
     * has the mod), and on dedicated servers that require their resource pack. Without the assets a client would
     * draw the item icon as the missing texture, so the icon is only used then.
     */
    private static volatile boolean assetsOnEveryClient;
    /** Items are only changed as they load while a server runs here, not when a client reads a chat tooltip. */
    private static volatile boolean serverRunning;

    private ArmoredElytra() {
    }

    private static ResourceKey<EquipmentAsset> wingedAsset(String material) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath("vanilla_plus_features", material + "_armored_elytra"));
    }

    private static Identifier wingedIcon(String material) {
        return Identifier.fromNamespaceAndPath("vanilla_plus_features", material + "_armored_elytra");
    }

    public static void serverStarting(MinecraftServer server) {
        assetsOnEveryClient = !server.isDedicatedServer() || server.isResourcePackRequired();
        serverRunning = true;
    }

    public static void serverStopped(MinecraftServer server) {
        serverRunning = false;
    }

    static boolean serverRunning() {
        return serverRunning;
    }

    public static boolean isArmored(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(DATA_KEY);
    }

    private static boolean isChestplate(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == EquipmentSlot.CHEST;
    }

    /** A chestplate (not an elytra, not already armored) on the left and an elytra on the right. */
    public static boolean canAttach(ItemStack chestplate, ItemStack elytra) {
        return ServerConfig.get().armoredElytra
                && chestplate.getCount() == 1 && isChestplate(chestplate) && !chestplate.has(DataComponents.GLIDER)
                && !isArmored(chestplate)
                && elytra.getCount() == 1 && elytra.has(DataComponents.GLIDER) && isChestplate(elytra) && !isArmored(elytra);
    }

    /** The chestplate with {@code elytra} stored inside it, or empty if the elytra can't be saved. */
    public static ItemStack attach(ItemStack chestplate, ItemStack elytra, HolderLookup.Provider registries) {
        return attach(chestplate, elytra, registries.createSerializationContext(NbtOps.INSTANCE));
    }

    /** As {@link #attach(ItemStack, ItemStack, HolderLookup.Provider)}, with registry-aware NBT ops. */
    static ItemStack attach(ItemStack chestplate, ItemStack elytra, DynamicOps<Tag> ops) {
        Optional<Tag> savedElytra = ItemStack.CODEC.encodeStart(ops, elytra.copyWithCount(1)).result();
        if (savedElytra.isEmpty()) {
            return ItemStack.EMPTY;
        }
        CompoundTag saved = new CompoundTag();
        saved.put(ELYTRA, savedElytra.get());
        // Only components the chestplate had changed from its item defaults are saved; the rest come back as defaults.
        if (!Objects.equals(chestplate.get(DataComponents.EQUIPPABLE), chestplate.getPrototype().get(DataComponents.EQUIPPABLE))) {
            Equippable.CODEC.encodeStart(ops, chestplate.get(DataComponents.EQUIPPABLE)).result()
                    .ifPresent(tag -> saved.put(EQUIPPABLE, tag));
        }
        if (hasOwnItemModel(chestplate)) {
            saved.putString(ITEM_MODEL, chestplate.get(DataComponents.ITEM_MODEL).toString());
        }
        ItemLore lore = chestplate.get(DataComponents.LORE);
        if (lore != null) {
            ItemLore.CODEC.encodeStart(ops, lore).result().ifPresent(tag -> saved.put(LORE, tag));
        }

        ItemStack armored = chestplate.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, armored, data -> data.put(DATA_KEY, saved));
        armored.set(DataComponents.GLIDER, Unit.INSTANCE);
        armored.set(DataComponents.LORE, armored.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).withLineAdded(ATTACHED_LINE));
        updateLook(armored, ops);
        return armored;
    }

    /** Keeps the chestplate's own name, replaced by a name given to the joined item, for detaching to restore. */
    static void rememberOwnName(ItemStack armored, Component name, DynamicOps<Tag> ops) {
        ComponentSerialization.CODEC.encodeStart(ops, name).result().ifPresent(tag ->
                CustomData.update(DataComponents.CUSTOM_DATA, armored, data -> data.getCompound(DATA_KEY)
                        .ifPresent(saved -> saved.put(CUSTOM_NAME, tag))));
    }

    /** What a grindstone gives back: the chestplate as it was, and the elytra exactly as it went in. */
    public record Parts(ItemStack chestplate, ItemStack elytra) {
    }

    /** Separates the two, or returns null when the stored elytra can't be read (nothing is changed then). */
    public static Parts detach(ItemStack armored, HolderLookup.Provider registries) {
        CompoundTag data = armored.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag saved = data.getCompoundOrEmpty(DATA_KEY);
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        Tag elytraTag = saved.get(ELYTRA);
        if (elytraTag == null) {
            return null;
        }
        Optional<ItemStack> elytra = ItemStack.CODEC.parse(ops, elytraTag).result();
        if (elytra.isEmpty() || elytra.get().isEmpty()) {
            return null;
        }

        ItemStack chestplate = armored.copy();
        data.remove(DATA_KEY);
        if (data.isEmpty()) {
            chestplate.remove(DataComponents.CUSTOM_DATA);
        } else {
            chestplate.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        }
        chestplate.remove(DataComponents.GLIDER);
        chestplate.set(DataComponents.EQUIPPABLE, originalEquippable(chestplate, saved, ops));
        chestplate.set(DataComponents.ITEM_MODEL, originalItemModel(chestplate, saved));
        Tag loreTag = saved.get(LORE);
        Optional<ItemLore> lore = loreTag == null ? Optional.empty() : ItemLore.CODEC.parse(ops, loreTag).result();
        if (lore.isPresent()) {
            chestplate.set(DataComponents.LORE, lore.get());
        } else {
            chestplate.remove(DataComponents.LORE);
        }
        Tag nameTag = saved.get(CUSTOM_NAME);
        if (nameTag != null) {
            ComponentSerialization.CODEC.parse(ops, nameTag).result()
                    .ifPresent(name -> chestplate.set(DataComponents.CUSTOM_NAME, name));
        }
        return new Parts(chestplate, elytra.get());
    }

    /**
     * The chestplate's own equippable component. If it had none of its own, this is the item's default, read
     * from the current item, so a diamond chestplate upgraded to netherite in a smithing table looks right.
     */
    private static Equippable originalEquippable(ItemStack stack, CompoundTag saved, DynamicOps<Tag> ops) {
        Tag stored = saved.get(EQUIPPABLE);
        if (stored != null) {
            Optional<Equippable> custom = Equippable.CODEC.parse(ops, stored).result();
            if (custom.isPresent()) {
                return custom.get();
            }
        }
        return stack.getPrototype().get(DataComponents.EQUIPPABLE);
    }

    /** The chestplate's own item model, or the current item's default one, as for the equippable component. */
    private static Identifier originalItemModel(ItemStack stack, CompoundTag saved) {
        Identifier stored = saved.getString(ITEM_MODEL).map(Identifier::tryParse).orElse(null);
        return stored != null ? stored : stack.getPrototype().get(DataComponents.ITEM_MODEL);
    }

    /** True when the chestplate's icon was changed from its item's default by something other than this mod. */
    private static boolean hasOwnItemModel(ItemStack stack) {
        Identifier model = stack.get(DataComponents.ITEM_MODEL);
        return model != null && !model.equals(stack.getPrototype().get(DataComponents.ITEM_MODEL))
                && !model.getNamespace().equals("vanilla_plus_features");
    }

    /**
     * Points the chestplate at the bundled look with wings, and its icon at the one with the elytra behind it,
     * when the server allows them; otherwise back at the plain chestplate. Chestplates from other mods keep their
     * own look and show no wings, and a chestplate with an icon of its own keeps that icon.
     */
    public static void updateLook(ItemStack armored, HolderLookup.Provider registries) {
        updateLook(armored, registries.createSerializationContext(NbtOps.INSTANCE));
    }

    /** As {@link #updateLook(ItemStack, HolderLookup.Provider)}, with registry-aware NBT ops. */
    static void updateLook(ItemStack armored, DynamicOps<Tag> ops) {
        CompoundTag saved = armored.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty(DATA_KEY);
        Equippable original = originalEquippable(armored, saved, ops);
        if (original == null) {
            return;
        }
        ServerConfig config = ServerConfig.get();
        String material = original.assetId()
                .map(ResourceKey::identifier)
                .filter(id -> id.getNamespace().equals("minecraft") && MATERIALS.contains(id.getPath()))
                .map(Identifier::getPath)
                .orElse(null);
        boolean winged = material != null && config.armoredElytraWings;

        Equippable wantedLook = original;
        if (winged) {
            wantedLook = new Equippable(original.slot(), original.equipSound(), Optional.of(wingedAsset(material)), original.cameraOverlay(),
                    original.allowedEntities(), original.dispensable(), original.swappable(), original.damageOnHurt(),
                    original.equipOnInteract(), original.canBeSheared(), original.shearingSound());
        }
        if (!wantedLook.equals(armored.get(DataComponents.EQUIPPABLE))) {
            armored.set(DataComponents.EQUIPPABLE, wantedLook);
        }

        Identifier ownIcon = originalItemModel(armored, saved);
        boolean plainIcon = Objects.equals(ownIcon, armored.getPrototype().get(DataComponents.ITEM_MODEL));
        Identifier wantedIcon = winged && plainIcon && config.armoredElytraIcons && assetsOnEveryClient ? wingedIcon(material) : ownIcon;
        if (!Objects.equals(wantedIcon, armored.get(DataComponents.ITEM_MODEL))) {
            armored.set(DataComponents.ITEM_MODEL, wantedIcon);
        }
    }

    /**
     * Once a second: keeps armored chestplates in every player's inventory in step with the settings and with
     * anything that changed their material, and gives ones made before 1.0.2 their icon.
     */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                // Every armored chestplate glides, so the glider check skips nearly everything cheaply.
                if (stack.has(DataComponents.GLIDER) && isArmored(stack)) {
                    updateLook(stack, player.registryAccess());
                }
            }
        }
    }
}

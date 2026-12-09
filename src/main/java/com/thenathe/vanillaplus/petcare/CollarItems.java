package com.thenathe.vanillaplus.petcare;

import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.CommonColors;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.DamageResistant;
import org.jspecify.annotations.Nullable;

/**
 * A pet collar is a vanilla name tag carrying data, so players without the mod can hold and use it. Its look comes
 * from the resource pack: the pack's name tag definition draws the collar for the custom model data string below and
 * the plain name tag for everything else, so a player without the pack sees an ordinary name tag, never a missing
 * texture.
 *
 * <p>A blank collar is crafted and put on a pet. A collar a pet left behind when it died names the pet and points at
 * the record the server keeps of it (see {@link FallenPet}); the pet itself is never stored in the item.
 */
public final class CollarItems {
    public static final String DATA_KEY = "vanilla_plus_features:pet_collar";
    /** The custom model data string the resource pack draws as a collar. */
    public static final String MODEL = "vanilla_plus_features:pet_collar";
    private static final String RECORD = "record";
    private static final String COPY = "copy";
    private static final String PET = "pet";
    /** Where wolves and cats save their collar's dye colour. */
    private static final String COLLAR_COLOUR = "CollarColor";
    /** Collars without a pet are red, like the collar a wolf or cat gets when it's tamed. */
    static final int DEFAULT_COLOUR = CommonColors.TEXTURE_TINT_COLORS.pick(DyeColor.RED) & 0xFFFFFF;

    /** Which pet a collar belongs to and which of its collars it is. */
    public record Reference(int record, int copy, UUID pet) {
    }

    private CollarItems() {
    }

    public static ItemStack blank() {
        ItemStack stack = new ItemStack(Items.NAME_TAG);
        stack.set(DataComponents.ITEM_NAME, Component.translatableWithFallback("item.vanilla_plus_features.pet_collar", "Pet Collar"));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(MODEL), List.of()));
        stack.set(DataComponents.LORE, new ItemLore(List.of(line("item.vanilla_plus_features.pet_collar.lore",
                "Put it on a tamed animal of yours"))));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.put(DATA_KEY, new CompoundTag()));
        return stack;
    }

    public static boolean isCollar(ItemStack stack) {
        if (!stack.is(Items.NAME_TAG)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(DATA_KEY);
    }

    public static boolean isBlank(ItemStack stack) {
        return isCollar(stack) && reference(stack) == null;
    }

    public static @Nullable Reference reference(ItemStack stack) {
        if (!stack.is(Items.NAME_TAG)) {
            return null;
        }
        CompoundTag saved = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty(DATA_KEY);
        if (!saved.contains(RECORD)) {
            return null;
        }
        try {
            return new Reference(saved.getIntOr(RECORD, 0), saved.getIntOr(COPY, 0), UUID.fromString(saved.getStringOr(PET, "")));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    /** The collar a pet leaves behind, pointing at its record, in the pet's own collar colour where it has one. */
    public static ItemStack forFallen(FallenPet fallen, HolderLookup.Provider registries) {
        ItemStack stack = blank();
        CompoundTag reference = new CompoundTag();
        reference.putInt(RECORD, fallen.id());
        reference.putInt(COPY, fallen.copy());
        reference.putString(PET, fallen.pet().toString());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.put(DATA_KEY, reference));
        stack.set(DataComponents.ITEM_NAME, Component.translatableWithFallback("item.vanilla_plus_features.pet_collar.of",
                "%s's Collar", fallen.name()));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                line("item.vanilla_plus_features.pet_collar.fell", "Fell at %s %s %s in %s", fallen.pos().getX(),
                        fallen.pos().getY(), fallen.pos().getZ(), PetCollars.dimensionName(fallen.dimension())),
                line("item.vanilla_plus_features.pet_collar.use", "Use it on a charged respawn anchor in the Nether"))));
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(collarColour(fallen.entity())));
        // Floats on lava and can't burn, like netherite.
        stack.set(DataComponents.DAMAGE_RESISTANT, new DamageResistant(
                registries.lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypeTags.IS_FIRE)));
        return stack;
    }

    /** Wolves and cats save the colour of the collar they wear; every other pet gets the default red. */
    static int collarColour(CompoundTag pet) {
        if (!pet.contains(COLLAR_COLOUR)) {
            return DEFAULT_COLOUR;
        }
        DyeColor colour = DyeColor.byId(pet.getByteOr(COLLAR_COLOUR, (byte) DyeColor.RED.getId()));
        return CommonColors.TEXTURE_TINT_COLORS.pick(colour) & 0xFFFFFF;
    }

    private static Component line(String key, String fallback, Object... arguments) {
        return Component.translatableWithFallback(key, fallback, arguments)
                .withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false));
    }
}

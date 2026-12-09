package com.thenathe.vanillaplus.mixin.catchup;

import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StemBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which fruit a stem grows, the stem it turns into, and what the fruit may sit on. */
@Mixin(StemBlock.class)
public interface StemBlockAccessor {
    @Accessor("fruit")
    ResourceKey<Block> vanillaPlus$fruit();

    @Accessor("attachedStem")
    ResourceKey<Block> vanillaPlus$attachedStem();

    @Accessor("fruitSupportBlocks")
    TagKey<Block> vanillaPlus$fruitSupportBlocks();
}

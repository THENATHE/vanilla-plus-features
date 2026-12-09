package com.thenathe.vanillaplus.chalk.mark;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thenathe.vanillaplus.chalk.item.ChalkVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;

/**
 * One chalk mark. It lives in the air block in front of the face it was drawn on: {@code space} is
 * that block, {@code face} points out of the supporting block into it, and {@code region} is the
 * part of the face that was clicked (0 to 8, read like a page, as in Chalk's orientation property).
 *
 * <p>{@code lit} records that this mark put a light block into its space, so the light is only ever
 * taken away by the mark that owns it.
 */
public record Mark(BlockPos space, Direction face, ChalkVariant variant, int region, boolean lit) {
    public static final int CENTER = 4;

    public static final Codec<Mark> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(Mark::space),
            Direction.CODEC.fieldOf("face").forGetter(Mark::face),
            DyeColor.CODEC.fieldOf("color").forGetter(mark -> mark.variant().color()),
            Codec.BOOL.optionalFieldOf("glow", false).forGetter(mark -> mark.variant().glow()),
            Codec.intRange(0, 8).fieldOf("orientation").forGetter(Mark::region),
            Codec.BOOL.optionalFieldOf("lit", false).forGetter(Mark::lit)
    ).apply(instance, (space, face, color, glow, region, lit) ->
            new Mark(space, face, new ChalkVariant(color, glow), region, lit)));

    public Mark {
        space = space.immutable();
    }

    public BlockPos support() {
        return space.relative(face.getOpposite());
    }

    public MarkShape shape() {
        return MarkShape.forRegion(region);
    }

    public Mark withLit(boolean newLit) {
        return new Mark(space, face, variant, region, newLit);
    }
}

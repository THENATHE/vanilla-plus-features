package com.thenathe.vanillaplus.mixin;

import com.thenathe.vanillaplus.pets.SwiftFlight;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tag files can't have load conditions, so the entry is taken out as they load; see {@link SwiftFlight}. */
@Mixin(TagLoader.class)
public abstract class SwiftFlightSourcesMixin {
    @Inject(method = "load", at = @At("RETURN"))
    private void vanillaPlus$leaveSwiftFlightToTemper(ResourceManager resources,
                                                     CallbackInfoReturnable<Map<Identifier, List<TagLoader.EntryWithSource>>> callback) {
        SwiftFlight.leaveSourcesToTemper(callback.getReturnValue());
    }
}

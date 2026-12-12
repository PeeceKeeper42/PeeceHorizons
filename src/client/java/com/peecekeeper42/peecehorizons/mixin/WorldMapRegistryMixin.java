package com.peecekeeper42.peecehorizons.mixin;

import com.peecekeeper42.peecehorizons.PeeceHorizons;
import com.peecekeeper42.peecehorizons.xaero.PeeceHorizonsWorldHighlighter;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.map.highlight.AbstractHighlighter;
import xaero.map.highlight.HighlighterRegistry;

/**
 * Registers the Distant Horizons highlighter at index 0 before Xaero's session freezes the registry, so
 * claim tints and other highlighters still draw over our base terrain.
 */
@Mixin(value = HighlighterRegistry.class, remap = false)
public abstract class WorldMapRegistryMixin {
    @Inject(method = "end", at = @At("HEAD"))
    private void peecehorizons$register(CallbackInfo ci) {
        List<AbstractHighlighter> highlighters = ((HighlighterRegistry) (Object) this).getHighlighters();
        if (!highlighters.contains(PeeceHorizonsWorldHighlighter.INSTANCE)) {
            highlighters.add(0, PeeceHorizonsWorldHighlighter.INSTANCE);
            PeeceHorizons.logger().info("[PeeceHorizons] registered the World Map highlighter");
        }
    }
}

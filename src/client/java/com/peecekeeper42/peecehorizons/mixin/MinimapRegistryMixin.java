package com.peecekeeper42.peecehorizons.mixin;

import com.peecekeeper42.peecehorizons.PeeceHorizons;
import com.peecekeeper42.peecehorizons.xaero.PeeceHorizonsMinimapHighlighter;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.common.minimap.highlight.AbstractHighlighter;
import xaero.common.minimap.highlight.HighlighterRegistry;

/** Registers the Distant Horizons highlighter with Xaero's Minimap before the registry is frozen. */
@Mixin(value = HighlighterRegistry.class, remap = false)
public abstract class MinimapRegistryMixin {
    @Inject(method = "end", at = @At("HEAD"))
    private void peecehorizons$register(CallbackInfo ci) {
        List<AbstractHighlighter> highlighters = ((HighlighterRegistry) (Object) this).getHighlighters();
        if (!highlighters.contains(PeeceHorizonsMinimapHighlighter.INSTANCE)) {
            highlighters.add(0, PeeceHorizonsMinimapHighlighter.INSTANCE);
            PeeceHorizons.logger().info("[PeeceHorizons] registered the Minimap highlighter");
        }
    }
}

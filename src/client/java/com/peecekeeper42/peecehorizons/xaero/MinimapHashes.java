package com.peecekeeper42.peecehorizons.xaero;

import net.minecraft.resources.Identifier;
import xaero.common.minimap.MinimapProcessor;
import xaero.common.minimap.highlight.DimensionHighlighterHandler;
import xaero.common.minimap.write.MinimapWriter;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.module.MinimapSession;

/**
 * Asks Xaero's Minimap to re-apply highlights for changed regions. {@link #region} only refreshes when the
 * region intersects the minimap's loaded area, {@link #all} bumps the version unconditionally.
 */
public final class MinimapHashes implements RegionColours.HashClearer {
    private static DimensionHighlighterHandler handler() {
        MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
        MinimapProcessor processor = session == null ? null : session.getProcessor();
        MinimapWriter writer = processor == null ? null : processor.getMinimapWriter();
        return writer == null ? null : writer.getDimensionHighlightHandler();
    }

    @Override
    public void region(Identifier dim, int rx, int rz) {
        DimensionHighlighterHandler handler = handler();
        if (handler != null) handler.requestRefresh(rx, rz);
    }

    @Override
    public void all() {
        DimensionHighlighterHandler handler = handler();
        if (handler != null) handler.requestRefresh();
    }
}

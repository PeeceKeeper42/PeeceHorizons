package com.peecekeeper42.peecehorizons.xaero;

import com.mojang.logging.LogUtils;
import com.peecekeeper42.peecehorizons.Diagnostics;
import com.peecekeeper42.peecehorizons.PeeceConfig;
import com.peecekeeper42.peecehorizons.dh.DhSource;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import xaero.common.minimap.MinimapProcessor;
import xaero.common.minimap.highlight.AbstractHighlighter;
import xaero.common.minimap.region.MinimapChunk;
import xaero.common.minimap.region.MinimapTile;
import xaero.common.minimap.write.MinimapWriter;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.info.render.compile.InfoDisplayCompiler;
import xaero.hud.minimap.module.MinimapSession;

/**
 * Paints Distant Horizons terrain into Xaero's Minimap. World Map 1.47 does not register its highlighters
 * with the Minimap (its compatibility hook is empty), so this class is needed on its own even when both maps
 * are installed.
 *
 * <p>Xaero only asks for highlight colours after {@link #regionHasHighlights} and {@link #chunkIsHighlit}
 * agree. With {@code super(true)} Xaero also creates highlight-only tiles for never-explored chunks; those
 * are exactly the chunks Distant Horizons is allowed to paint.</p>
 */
public final class PeeceHorizonsMinimapHighlighter extends AbstractHighlighter {
    public static final PeeceHorizonsMinimapHighlighter INSTANCE = new PeeceHorizonsMinimapHighlighter();

    private static final Logger LOG = LogUtils.getLogger();
    private static volatile boolean broken;

    private PeeceHorizonsMinimapHighlighter() {
        super(true);
    }

    private static boolean on() {
        return !broken && !DhSource.isDisabled() && PeeceConfig.enabled() && PeeceConfig.paintMinimap();
    }

    private static void fail(Throwable e) {
        if (!broken) LOG.error("[PeeceHorizons] Minimap highlighter failed; painting is off until restart", e);
        broken = true;
    }

    private static MinimapWriter writer() {
        MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
        MinimapProcessor processor = session == null ? null : session.getProcessor();
        return processor == null ? null : processor.getMinimapWriter();
    }

    /**
     * Xaero's Minimap keeps its terrain tiles in RAM only; a tile in the currently loaded block grid with
     * {@code hasTerrain()} is real explored terrain and must never be overpainted.
     */
    private static boolean xaeroHasTerrain(int cx, int cz) {
        MinimapWriter writer = writer();
        MinimapChunk[][] blocks = writer == null ? null : writer.getLoadedBlocks();
        if (blocks == null) return false;
        int ox = (cx >> 2) - writer.getLoadedMapChunkX();
        int oz = (cz >> 2) - writer.getLoadedMapChunkZ();
        if (ox < 0 || oz < 0 || ox >= blocks.length || oz >= blocks.length) return false;
        MinimapChunk chunk = blocks[ox][oz];
        if (chunk == null) return false;
        MinimapTile tile = chunk.getTile(cx & 3, cz & 3);
        return tile != null && tile.hasTerrain();
    }

    /** {@code Integer.MAX_VALUE} is Xaero's surface layer; any other value means the cave view is active. */
    private static int caveLayer() {
        MinimapWriter writer = writer();
        return writer == null ? Integer.MAX_VALUE : writer.getLoadedCaving();
    }

    @Override
    public boolean regionHasHighlights(ResourceKey<Level> dim, int rx, int rz) {
        try {
            if (!on()) return false;
            Identifier d = dim.identifier();
            Diagnostics.REGION_QUERIES.incrementAndGet();
            if (!DhSource.hasRegion(d, rx, rz)) {
                Diagnostics.REGION_NO_DH_DATA.incrementAndGet();
                return false;
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    @Override
    public boolean chunkIsHighlit(ResourceKey<Level> dim, int cx, int cz) {
        try {
            if (!on() || !DhSource.hasChunk(dim.identifier(), cx, cz)) return false;
            return !PeeceConfig.paintOnlyUnexplored() || !xaeroHasTerrain(cx, cz);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    @Override
    public int[] getChunkHighlitColor(ResourceKey<Level> dim, int cx, int cz) {
        try {
            if (!chunkIsHighlit(dim, cx, cz)) return null;
            Diagnostics.CHUNK_COLOUR_CALLS.incrementAndGet();
            Identifier d = dim.identifier();
            // The surface layer only; in a cave view Xaero must show its own cave terrain.
            if (!DhSource.isCeiling(d) && caveLayer() != Integer.MAX_VALUE) return null;
            int[] region = RegionColours.get(d, cx >> 5, cz >> 5);
            if (region == null) return null;
            int x0 = (cx & 31) << 4;
            int z0 = (cz & 31) << 4;
            for (int z = 0; z < 16; z++) {
                System.arraycopy(region, (z0 + z) * RegionColours.SIZE + x0, resultStore, z << 4, 16);
            }
            return resultStore;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return null;
        }
    }

    @Override
    public void addBlockHighlightTooltips(InfoDisplayCompiler compiler, ResourceKey<Level> dim, int x, int z,
                                          int w) {
    }
}

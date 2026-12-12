package com.peecekeeper42.peecehorizons.xaero;

import com.mojang.logging.LogUtils;
import com.peecekeeper42.peecehorizons.Diagnostics;
import com.peecekeeper42.peecehorizons.PeeceConfig;
import com.peecekeeper42.peecehorizons.dh.DhSource;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import xaero.map.highlight.ChunkHighlighter;
import xaero.map.region.texture.LeafRegionTexture;

/**
 * Paints Distant Horizons terrain into Xaero's World Map as an opaque highlight. Built with
 * {@code super(true)} so Xaero creates textures for highlight-only regions, which is what gives us the
 * unexplored chunks in the first place. Real Xaero terrain always wins: a chunk that already has height data
 * in the leaf texture being processed returns {@code null}.
 */
public final class PeeceHorizonsWorldHighlighter extends ChunkHighlighter {
    public static final PeeceHorizonsWorldHighlighter INSTANCE = new PeeceHorizonsWorldHighlighter();

    private static final Logger LOG = LogUtils.getLogger();
    private static final int UNDISCOVERED = 32767;
    private static volatile boolean broken;

    private PeeceHorizonsWorldHighlighter() {
        super(true);
    }

    private static boolean on() {
        return !broken && !DhSource.isDisabled() && PeeceConfig.enabled() && PeeceConfig.paintWorldMap();
    }

    private static void fail(Throwable e) {
        if (!broken) LOG.error("[PeeceHorizons] World Map highlighter failed; painting is off until restart", e);
        broken = true;
    }

    @Override
    public int calculateRegionHash(ResourceKey<Level> dim, int rx, int rz) {
        return on() ? RegionColours.version(dim.identifier(), rx, rz) : 0;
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
            return on() && DhSource.hasChunk(dim.identifier(), cx, cz);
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
            LeafRegionTexture texture = LeafTextures.CURRENT.get();
            if (texture != null) {
                // FR-4: never overdraw real Xaero terrain. 32767 is Xaero's "no height" sentinel.
                if (PeeceConfig.paintOnlyUnexplored()
                        && texture.getHeight((cx & 3) << 4, (cz & 3) << 4) != UNDISCOVERED) {
                    return null;
                }
                // We paint the surface layer only. In overworld-style dimensions Xaero's cave view must stay
                // Xaero's; ceiling dimensions (the Nether) already show their floor.
                if (!DhSource.isCeiling(d)
                        && texture.getTileChunk().getInRegion().getCaveLayer() != Integer.MAX_VALUE) {
                    return null;
                }
            }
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
    protected int[] getColors(ResourceKey<Level> dim, int cx, int cz) {
        return null;
    }

    @Override
    public Component getChunkHighlightSubtleTooltip(ResourceKey<Level> dim, int cx, int cz) {
        return null;
    }

    @Override
    public Component getChunkHighlightBluntTooltip(ResourceKey<Level> dim, int cx, int cz) {
        return null;
    }

    @Override
    public Component getBlockHighlightSubtleTooltip(ResourceKey<Level> dim, int x, int z) {
        return null;
    }

    @Override
    public Component getBlockHighlightBluntTooltip(ResourceKey<Level> dim, int x, int z) {
        return null;
    }

    @Override
    public void addMinimapBlockHighlightTooltips(List<Component> list, ResourceKey<Level> dim, int x, int z, int w) {
    }
}

package com.peecekeeper42.peecehorizons.xaero;

import xaero.map.region.texture.LeafRegionTexture;

/**
 * The World Map leaf texture Xaero is currently applying highlights to. Set by
 * {@code LeafTextureMixin} around {@code LeafRegionTexture.applyHighlights}; the terrain highlighter uses it
 * to tell whether a chunk already has real Xaero terrain.
 */
public final class LeafTextures {
    public static final ThreadLocal<LeafRegionTexture> CURRENT = new ThreadLocal<>();

    private LeafTextures() {
    }
}

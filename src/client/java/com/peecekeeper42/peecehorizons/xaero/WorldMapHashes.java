package com.peecekeeper42.peecehorizons.xaero;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.MapProcessor;
import xaero.map.WorldMapSession;
import xaero.map.world.MapDimension;
import xaero.map.world.MapWorld;

/**
 * Drops Xaero World Map's cached region highlight hashes so changed regions re-render. Main thread only.
 * Every entry point tolerates a missing or closing world map session: the mod must stay harmless when Xaero
 * is installed but the player is not in a world.
 */
public final class WorldMapHashes implements RegionColours.HashClearer {
    private static MapWorld world() {
        WorldMapSession session = WorldMapSession.getCurrentSession();
        MapProcessor processor = session == null ? null : session.getMapProcessor();
        return processor == null ? null : processor.getMapWorld();
    }

    @Override
    public void region(Identifier dim, int rx, int rz) {
        MapWorld world = world();
        MapDimension dimension = world == null ? null
                : world.getDimension(ResourceKey.create(Registries.DIMENSION, dim));
        if (dimension != null && dimension.getHighlightHandler() != null) {
            dimension.getHighlightHandler().clearCachedHash(rx, rz);
        }
    }

    @Override
    public void all() {
        MapWorld world = world();
        if (world != null) world.clearAllCachedHighlightHashes();
    }
}

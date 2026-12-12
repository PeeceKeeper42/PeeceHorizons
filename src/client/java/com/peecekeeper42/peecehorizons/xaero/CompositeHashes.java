package com.peecekeeper42.peecehorizons.xaero;

import java.util.Arrays;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/** Fans a hash invalidation out to every installed map; null members (map not installed) are dropped. */
public final class CompositeHashes implements RegionColours.HashClearer {
    private final RegionColours.HashClearer[] parts;

    public CompositeHashes(RegionColours.HashClearer... parts) {
        this.parts = Arrays.stream(parts).filter(Objects::nonNull).toArray(RegionColours.HashClearer[]::new);
    }

    @Override
    public void region(Identifier dim, int rx, int rz) {
        for (RegionColours.HashClearer part : parts) part.region(dim, rx, rz);
    }

    @Override
    public void all() {
        for (RegionColours.HashClearer part : parts) part.all();
    }
}

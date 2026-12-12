package com.peecekeeper42.peecehorizons.mixin;

import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies a Xaero mixin only when that map and Distant Horizons are both installed. Without this, the mod
 * would still start with a missing map, and Mixin would fail to resolve the target classes.
 */
public final class PeeceMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        FabricLoader loader = FabricLoader.getInstance();
        if (!loader.isModLoaded("distanthorizons")) return false;
        if (mixinClassName.endsWith("WorldMapRegistryMixin") || mixinClassName.endsWith("LeafTextureMixin")) {
            return loader.isModLoaded("xaeroworldmap");
        }
        if (mixinClassName.endsWith("MinimapRegistryMixin")) {
            return loader.isModLoaded("xaerominimap");
        }
        return true;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}

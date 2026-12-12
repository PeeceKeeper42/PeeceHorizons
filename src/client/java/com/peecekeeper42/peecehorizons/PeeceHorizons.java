package com.peecekeeper42.peecehorizons;

import com.mojang.brigadier.Command;
import com.peecekeeper42.peecehorizons.xaero.CompositeHashes;
import com.peecekeeper42.peecehorizons.xaero.MinimapHashes;
import com.peecekeeper42.peecehorizons.xaero.RegionColours;
import com.peecekeeper42.peecehorizons.xaero.WorldMapHashes;
import com.peecekeeper42.peecehorizons.xaero.XaeroColours;
import com.peecekeeper42.peecehorizons.dh.DhSource;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entry point. Everything Xaero/Distant Horizons specific is behind a mod-presence check, so a missing or
 * incompatible dependency leaves the mod idle instead of crashing the game.
 */
public final class PeeceHorizons implements ClientModInitializer {
    public static final String MOD_ID = "peecehorizons";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    private static volatile boolean dhAvailable;
    private static volatile boolean minimapAvailable;
    private static volatile boolean worldMapAvailable;

    public static boolean dhAvailable() {
        return dhAvailable;
    }

    public static boolean minimapAvailable() {
        return minimapAvailable;
    }

    public static boolean worldMapAvailable() {
        return worldMapAvailable;
    }

    public static Logger logger() {
        return LOG;
    }

    @Override
    public void onInitializeClient() {
        PeeceConfig.load();

        FabricLoader loader = FabricLoader.getInstance();
        dhAvailable = loader.isModLoaded("distanthorizons");
        minimapAvailable = loader.isModLoaded("xaerominimap");
        worldMapAvailable = loader.isModLoaded("xaeroworldmap");

        registerTick();
        registerConnectionEvents();
        registerCommands();

        if (!dhAvailable) {
            LOG.info("[PeeceHorizons] Distant Horizons is not installed; terrain painting is idle.");
            return;
        }
        if (!minimapAvailable && !worldMapAvailable) {
            LOG.info("[PeeceHorizons] Xaero's Minimap/World Map are not installed; terrain painting is idle.");
            return;
        }

        try {
            RegionColours.install(DhSource::computeRegion, new CompositeHashes(
                    minimapAvailable ? new MinimapHashes() : null,
                    worldMapAvailable ? new WorldMapHashes() : null));
            DhSource.init();
            LOG.info("[PeeceHorizons] ready (minimap={}, worldMap={}, config={})",
                    minimapAvailable, worldMapAvailable, PeeceConfig.path());
        } catch (RuntimeException | LinkageError e) {
            LOG.error("[PeeceHorizons] could not start the Distant Horizons bridge; painting is off", e);
        }
    }

    private static void registerTick() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (PeeceConfig.poll()) {
                LOG.info("[PeeceHorizons] configuration reloaded");
                if (dhAvailable) {
                    XaeroColours.clear();
                    RegionColours.clearAll();
                }
            }
            if (dhAvailable) {
                try {
                    DhSource.tick();
                } catch (RuntimeException | LinkageError e) {
                    LOG.error("[PeeceHorizons] client tick failed; painting may be disabled", e);
                }
            }
        });
    }

    private static void registerConnectionEvents() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (dhAvailable) XaeroColours.resetFailure();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            if (dhAvailable) {
                try {
                    DhSource.reset();
                } catch (RuntimeException | LinkageError e) {
                    LOG.warn("[PeeceHorizons] could not detach from Distant Horizons on disconnect", e);
                }
                XaeroColours.clear();
            }
        });
    }

    private static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommands.literal("peecehorizons")
                        .then(ClientCommands.literal("reload").executes(context -> {
                            PeeceConfig.load();
                            if (dhAvailable) {
                                XaeroColours.clear();
                                RegionColours.clearAll();
                            }
                            feedback(context.getSource(), "Configuration reloaded.");
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(ClientCommands.literal("status").executes(context -> {
                            String status = dhAvailable ? DhSource.status() : "Distant Horizons is not installed.";
                            feedback(context.getSource(), status);
                            feedback(context.getSource(), "Regions: " + RegionColours.stats());
                            return Command.SINGLE_SUCCESS;
                        }))
                        .executes(context -> {
                            feedback(context.getSource(), "Usage: /peecehorizons reload | status");
                            return Command.SINGLE_SUCCESS;
                        })));
    }

    private static void feedback(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source,
                                 String message) {
        source.sendFeedback(Component.literal("[PeeceHorizons] " + message).withStyle(ChatFormatting.GRAY));
    }
}

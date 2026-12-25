package com.yutong.flag.event;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development-only headless smoke aid: -Dyutongflag.smokeTicks=N halts a
 * dedicated server cleanly after N ticks. Zero (the default) disables it.
 */
@Mod.EventBusSubscriber(modid = "yutong_flag")
public final class DevSmokeHandler {
    private static final String PROPERTY = "yutongflag.smokeTicks";
    private static final Logger LOGGER = LoggerFactory.getLogger("yutong_flag-smoke");
    private static int targetTicks;
    private static int elapsedTicks;
    private static boolean haltRequested;
    private static boolean invalidWarned;

    private DevSmokeHandler() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        elapsedTicks = 0;
        haltRequested = false;
        targetTicks = 0;
        String raw = System.getProperty(PROPERTY, "0");
        try {
            int parsed = Integer.parseInt(raw.trim());
            if (parsed < 0) {
                throw new NumberFormatException("negative tick count");
            }
            targetTicks = parsed;
        } catch (NumberFormatException ex) {
            if (!invalidWarned) {
                invalidWarned = true;
                LOGGER.warn("Ignoring invalid {} value '{}'; automatic halt disabled.", PROPERTY, raw);
            }
        }
        if (targetTicks > 0) {
            LOGGER.info("Development smoke halt scheduled after {} server ticks.", targetTicks);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || targetTicks <= 0 || haltRequested) {
            return;
        }
        elapsedTicks++;
        if (elapsedTicks >= targetTicks) {
            haltRequested = true;
            MinecraftServer server = event.getServer();
            LOGGER.info("Development smoke target reached after {} ticks; stopping server.", elapsedTicks);
            server.halt(false);
        }
    }
}

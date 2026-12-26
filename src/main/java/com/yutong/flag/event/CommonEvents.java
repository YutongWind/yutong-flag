package com.yutong.flag.event;

import com.yutong.flag.command.FlagCommand;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.logic.FlagWorldViews;
import com.yutong.flag.logic.ServerImageLibrary;
import com.yutong.flag.logic.ServerPerformanceProbe;
import com.yutong.flag.network.ImageTransferManager;
import com.yutong.flag.network.ModNetwork;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class CommonEvents {
    private CommonEvents() { }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
        FlagService.onPlayerLoggedOut(event.getEntity().getUUID());
        ImageTransferManager.onLogout(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            FlagWorldViews.syncAll(player);
            ModNetwork.sendRenderSettings(player, FlagConfig.maxRenderDistance());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        FlagService.onServerStopping();
        ServerPerformanceProbe.clear();
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        ServerPerformanceProbe.clear();
        ServerImageLibrary.ensureGallery();
        FlagService.migrateLegacy(event.getServer());
        FlagService.reconcileLoaded(event.getServer());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            ServerPerformanceProbe.beginTick(event.getServer(), System.nanoTime());
        } else if (event.phase == TickEvent.Phase.END) {
            ServerPerformanceProbe.endTick(System.nanoTime());
            ImageTransferManager.tick(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) { FlagCommand.register(event.getDispatcher()); }
}

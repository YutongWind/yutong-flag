package com.yutong.flag.event;

import com.yutong.flag.YutongFlag;
import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.network.ModNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

/** Pushes server-side rendering limits to already connected clients when the config reloads. */
@Mod.EventBusSubscriber(modid = YutongFlag.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ConfigEvents {
    private ConfigEvents() { }

    @SubscribeEvent
    public static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != FlagConfig.SPEC) { return; }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) { return; }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ModNetwork.sendRenderSettings(player, FlagConfig.maxRenderDistance());
        }
    }
}

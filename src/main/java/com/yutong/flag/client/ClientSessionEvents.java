package com.yutong.flag.client;

import com.yutong.flag.YutongFlag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Disconnect cleanup for client-only console drafts and the cached gallery ordering. */
@Mod.EventBusSubscriber(modid = YutongFlag.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientSessionEvents {
    private ClientSessionEvents() { }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FlagControlScreen.clearSessionState();
        FlagWorldRenderer.clearSession();
        FlagWorldRenderer.resetRenderPolicy();
        ClientImageCache.clearPendingRequests();
        ClientPerformanceProbe.clearSession();
    }

    @SubscribeEvent
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        FlagWorldRenderer.clearSession();
        ClientImageCache.clearPendingRequests();
        ClientPerformanceProbe.clearSession();
    }
}

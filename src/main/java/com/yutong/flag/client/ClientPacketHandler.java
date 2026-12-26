package com.yutong.flag.client;

import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.logic.RequestResult;
import com.yutong.flag.network.FlagStateSyncPacket;
import com.yutong.flag.network.GallerySyncPacket;
import com.yutong.flag.network.ImageChunkPacket;
import com.yutong.flag.network.OpenControlGuiPacket;
import com.yutong.flag.network.FlagPanelBindResultPacket;
import com.yutong.flag.network.FlagRenameResultPacket;
import com.yutong.flag.network.FlagViewSyncPacket;
import com.yutong.flag.network.RenderSettingsPacket;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Client-only packet actions, invoked on the render thread by ModNetwork. */
@OnlyIn(Dist.CLIENT)
public final class ClientPacketHandler {
    private ClientPacketHandler() {
    }

    public static void handleOpenGui(OpenControlGuiPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new FlagControlScreen(packet.target(), packet.snapshot(), packet.bound(), packet.panelHand()));
    }

    public static void handleStateSync(FlagStateSyncPacket packet) {
        FlagControlScreen.receiveStateSync(packet.target(), packet.snapshot(), packet.lastResult(), packet.uploadId());
    }

    public static void handlePanelBindResult(FlagPanelBindResultPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof FlagControlScreen screen) {
            screen.applyPanelBindResult(packet.result());
        }
    }

    public static void handleRenameResult(FlagRenameResultPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof FlagControlScreen screen && screen.matches(packet.target())) {
            screen.applyRenameResult(packet.result(), packet.currentName());
        }
    }

    public static void handleGallery(GallerySyncPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof FlagControlScreen screen) {
            screen.applyGallery(packet.ids());
        }
    }

    public static void handleImageChunk(ImageChunkPacket packet) {
        long probeStarted = ClientPerformanceProbe.beginImageWork();
        try {
            ClientImageCache.handleChunk(packet);
        } finally {
            ClientPerformanceProbe.endImageWork(probeStarted);
        }
    }

    public static void handleFlagView(FlagViewSyncPacket packet) {
        ClientPerformanceProbe.countViewPacket(packet.present());
        FlagWorldRenderer.handleSync(packet);
    }
    public static void handleRenderSettings(RenderSettingsPacket packet) {
        ClientPerformanceProbe.countRenderSettings();
        FlagWorldRenderer.handleRenderSettings(packet);
    }
}

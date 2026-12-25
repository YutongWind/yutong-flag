package com.yutong.flag.client;

import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.logic.RequestResult;
import com.yutong.flag.network.FlagStateSyncPacket;
import com.yutong.flag.network.GallerySyncPacket;
import com.yutong.flag.network.ImageChunkPacket;
import com.yutong.flag.network.OpenControlGuiPacket;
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
        minecraft.setScreen(new FlagControlScreen(packet.pos(), packet.snapshot()));
    }

    public static void handleStateSync(FlagStateSyncPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof FlagControlScreen screen && screen.matches(packet.pos())) {
            screen.applyServerSync(packet.snapshot(), packet.lastResult(), packet.uploadId());
        }
    }

    public static void handleGallery(GallerySyncPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof FlagControlScreen screen) {
            screen.applyGallery(packet.ids());
        }
    }

    public static void handleImageChunk(ImageChunkPacket packet) {
        ClientImageCache.handleChunk(packet);
    }
}

package com.yutong.flag.client;

import com.yutong.flag.YutongFlag;
import com.yutong.flag.registry.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only loaded on the physical client. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = YutongFlag.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FLAG_ENTITY.get(), FlagEntityRenderer::new);
    }
}

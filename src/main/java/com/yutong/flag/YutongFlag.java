package com.yutong.flag;

import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.event.CommonEvents;
import com.yutong.flag.event.DevSmokeHandler;
import com.yutong.flag.registry.ModBlockEntities;
import com.yutong.flag.registry.ModBlocks;
import com.yutong.flag.registry.ModCreativeTabs;
import com.yutong.flag.registry.ModEntities;
import com.yutong.flag.registry.ModItems;
import com.yutong.flag.network.ModNetwork;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(YutongFlag.MODID)
public class YutongFlag {
    public static final String MODID = "yutong_flag";

    public YutongFlag() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.register(bus);
        ModItems.register(bus);
        ModBlockEntities.register(bus);
        ModEntities.register(bus);
        ModCreativeTabs.register(bus);
        FlagConfig.register();
        ModNetwork.register();
        MinecraftForge.EVENT_BUS.register(CommonEvents.class);
        MinecraftForge.EVENT_BUS.register(DevSmokeHandler.class);
    }
}

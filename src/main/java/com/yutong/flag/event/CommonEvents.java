package com.yutong.flag.event;

import com.yutong.flag.YutongFlag;
import com.yutong.flag.command.FlagCommand;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.registry.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class CommonEvents {
    private CommonEvents() {
    }

    /** Called explicitly on the mod event bus by {@link YutongFlag}. */
    public static void onBuildTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(ModItems.FLAG_BASE);
            event.accept(ModItems.FLAG_TOP);
            event.accept(ModItems.FLAG_POLE);
            event.accept(ModItems.FLAG_POLE_SPECIAL);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
        FlagService.onPlayerLoggedOut(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        FlagService.onServerStopping();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        FlagCommand.register(event.getDispatcher());
    }
}

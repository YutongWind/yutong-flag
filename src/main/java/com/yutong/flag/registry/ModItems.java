package com.yutong.flag.registry;

import com.yutong.flag.YutongFlag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, YutongFlag.MODID);

    public static final RegistryObject<Item> FLAG_BASE = ITEMS.register("flag_base",
            () -> new BlockItem(ModBlocks.FLAG_BASE.get(), new Item.Properties()));
    public static final RegistryObject<Item> FLAG_TOP = ITEMS.register("flag_top",
            () -> new BlockItem(ModBlocks.FLAG_TOP.get(), new Item.Properties()));
    public static final RegistryObject<Item> FLAG_POLE = ITEMS.register("flag_pole",
            () -> new BlockItem(ModBlocks.FLAG_POLE.get(), new Item.Properties()));
    public static final RegistryObject<Item> FLAG_POLE_SPECIAL = ITEMS.register("flag_pole_special",
            () -> new BlockItem(ModBlocks.FLAG_POLE_SPECIAL.get(), new Item.Properties()));
    public static final RegistryObject<Item> FLAG_CONTROL_PANEL = ITEMS.register("flag_control_panel",
            () -> new com.yutong.flag.item.FlagControlPanelItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> FLAG_WRENCH = ITEMS.register("flag_wrench",
            () -> new com.yutong.flag.item.FlagWrenchItem(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}

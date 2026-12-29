package com.yutong.flag.registry;

import com.yutong.flag.YutongFlag;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Dedicated creative inventory entry; its icon is an override of the base item model. */
public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, YutongFlag.MODID);

    public static final RegistryObject<CreativeModeTab> YUTONG_FLAG = TABS.register("yutong_flag",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.yutong_flag"))
                    .icon(() -> {
                        ItemStack icon = new ItemStack(ModItems.FLAG_BASE.get());
                        CompoundTag tag = new CompoundTag();
                        tag.putInt("CustomModelData", 1);
                        icon.setTag(tag);
                        return icon;
                    })
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.FLAG_BASE.get());
                        output.accept(ModItems.FLAG_TOP.get());
                        output.accept(ModItems.FLAG_POLE.get());
                        output.accept(ModItems.FLAG_POLE_SPECIAL.get());
                        output.accept(ModItems.FLAG_CONTROL_PANEL.get());
                        output.accept(ModItems.FLAG_WRENCH.get());
                    })
                    .build());

    private ModCreativeTabs() { }

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }
}

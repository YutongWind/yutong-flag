package com.yutong.flag.registry;

import com.yutong.flag.YutongFlag;
import com.yutong.flag.block.SpecialFlagBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, YutongFlag.MODID);

    public static final RegistryObject<BlockEntityType<SpecialFlagBlockEntity>> SPECIAL_FLAG_BE =
            BLOCK_ENTITIES.register("flag_pole_special_be",
                    () -> BlockEntityType.Builder.of(SpecialFlagBlockEntity::new,
                            ModBlocks.FLAG_POLE_SPECIAL.get()).build(null));

    private ModBlockEntities() {
    }

    public static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
    }
}

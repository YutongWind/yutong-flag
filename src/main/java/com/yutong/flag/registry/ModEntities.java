package com.yutong.flag.registry;

import com.yutong.flag.YutongFlag;
import com.yutong.flag.entity.FlagEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, YutongFlag.MODID);

    public static final RegistryObject<EntityType<FlagEntity>> FLAG_ENTITY =
            ENTITY_TYPES.register("flag_entity", () -> EntityType.Builder.of(FlagEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.5F)
                    .clientTrackingRange(10)
                    // Every server tick carries the latest authoritative position.
                    .updateInterval(1)
                    .build(new ResourceLocation(YutongFlag.MODID, "flag_entity").toString()));

    private ModEntities() {
    }

    public static void register(IEventBus bus) {
        ENTITY_TYPES.register(bus);
    }
}

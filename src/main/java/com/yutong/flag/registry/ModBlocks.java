package com.yutong.flag.registry;

import com.yutong.flag.YutongFlag;
import com.yutong.flag.block.PoleBlock;
import com.yutong.flag.block.SpecialFlagBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, YutongFlag.MODID);

    private static BlockBehaviour.Properties woodProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .instrument(NoteBlockInstrument.BASS)
                .strength(2.0F, 3.0F)
                .noOcclusion()
                .sound(SoundType.WOOD)
                .requiresCorrectToolForDrops();
    }

    private static VoxelShape baseShape() {
        return Shapes.or(
                Shapes.box(1.0 / 16.0, 0.0, 1.0 / 16.0, 15.0 / 16.0, 4.0 / 16.0, 15.0 / 16.0),
                Shapes.box(4.0 / 16.0, 4.0 / 16.0, 4.0 / 16.0, 12.0 / 16.0, 8.0 / 16.0, 12.0 / 16.0));
    }

    private static VoxelShape topShape() {
        return Shapes.or(
                Shapes.box(4.0 / 16.0, 0.0, 4.0 / 16.0, 12.0 / 16.0, 8.0 / 16.0, 12.0 / 16.0),
                Shapes.box(6.0 / 16.0, 8.0 / 16.0, 6.0 / 16.0, 10.0 / 16.0, 1.0, 10.0 / 16.0));
    }

    private static VoxelShape poleShape() {
        return Shapes.box(6.0 / 16.0, 0.0, 6.0 / 16.0, 10.0 / 16.0, 1.0, 10.0 / 16.0);
    }

    public static final RegistryObject<Block> FLAG_BASE =
            BLOCKS.register("flag_base", () -> new PoleBlock(woodProperties(), baseShape()));
    public static final RegistryObject<Block> FLAG_TOP =
            BLOCKS.register("flag_top", () -> new PoleBlock(woodProperties(), topShape()));
    public static final RegistryObject<Block> FLAG_POLE =
            BLOCKS.register("flag_pole", () -> new PoleBlock(woodProperties(), poleShape()));
    public static final RegistryObject<Block> FLAG_POLE_SPECIAL =
            BLOCKS.register("flag_pole_special", () -> new SpecialFlagBlock(woodProperties(), poleShape()));

    private ModBlocks() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}

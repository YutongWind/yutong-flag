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

    private static BlockBehaviour.Properties metalProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                .strength(2.0F, 3.0F)
                .noOcclusion()
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops();
    }

    /** Pixel-space helper: the supplied artwork is a 16 px cube per part. */
    private static VoxelShape pixels(double x1, double y1, double z1, double x2, double y2, double z2) {
        return Shapes.box(x1 / 16.0, y1 / 16.0, z1 / 16.0, x2 / 16.0, y2 / 16.0, z2 / 16.0);
    }

    private static VoxelShape baseShape() {
        return Shapes.or(
                pixels(0, 0, 0, 16, 1, 16), pixels(0, 1, 0, 16, 3, 16),
                pixels(3, 3, 3, 13, 5, 13), pixels(5, 5, 5, 11, 10, 11),
                pixels(5, 10, 5, 11, 11, 11), pixels(4.5, 11, 4.5, 11.5, 13, 11.5),
                pixels(6, 13, 6, 10, 16, 10), pixels(13, 3, 1, 15, 4, 3),
                pixels(13, 3, 13, 15, 4, 15), pixels(1, 3, 1, 3, 4, 3),
                pixels(1, 3, 13, 3, 4, 15), pixels(10.55, 4.2, 7, 12.55, 9.2, 9),
                pixels(3.45, 4.2, 7, 5.45, 9.2, 9), pixels(7, 4.2, 3.45, 9, 9.2, 5.45),
                pixels(7, 4.2, 10.55, 9, 9.2, 12.55));
    }

    private static VoxelShape topShape() {
        return Shapes.or(
                pixels(6, 0, 6, 10, 5, 10), pixels(5.5, 5, 5.5, 10.5, 7, 10.5),
                pixels(6.5, 7, 6.5, 9.5, 8, 9.5), pixels(6, 8, 6, 10, 9, 10),
                pixels(5, 9, 5, 11, 10, 11), pixels(5, 10, 4, 11, 14, 12),
                pixels(4, 10, 5, 12, 14, 11), pixels(5, 14, 5, 11, 15, 11),
                pixels(6, 15, 6, 10, 16, 10));
    }

    private static VoxelShape poleShape() {
        return pixels(6, 0, 6, 10, 16, 10);
    }

    private static VoxelShape specialShape() {
        return Shapes.or(
                pixels(6, 0, 6, 10, 16, 10), pixels(5, 6, 5, 11, 12, 11),
                pixels(5.5, 5, 5.5, 10.5, 6, 10.5), pixels(5.5, 12, 5.5, 10.5, 13, 10.5),
                pixels(6, 7, 4, 10, 11, 5), pixels(9, 3.5, 3, 11, 10.5, 4),
                pixels(7, 8, 2, 9, 10, 4), pixels(11, 4, 0, 13, 6, 3));
    }

    public static final RegistryObject<Block> FLAG_BASE =
            BLOCKS.register("flag_base", () -> new PoleBlock(metalProperties(), baseShape()));
    public static final RegistryObject<Block> FLAG_TOP =
            BLOCKS.register("flag_top", () -> new PoleBlock(metalProperties(), topShape()));
    public static final RegistryObject<Block> FLAG_POLE =
            BLOCKS.register("flag_pole", () -> new PoleBlock(metalProperties(), poleShape()));
    public static final RegistryObject<Block> FLAG_POLE_SPECIAL =
            BLOCKS.register("flag_pole_special", () -> new SpecialFlagBlock(metalProperties(), specialShape()));

    private ModBlocks() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}

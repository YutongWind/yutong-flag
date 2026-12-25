package com.yutong.flag.logic;

import com.yutong.flag.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import java.util.ArrayList;
import java.util.List;

/** Bottom-to-top contiguity check: base, special, at least one pole, top. Every cell is structural. */
public final class FlagStructure {
    private FlagStructure() { }

    public static boolean isValid(LevelReader level, BlockPos special) {
        List<StructureShape.Role> observed = new ArrayList<>();
        observed.add(role(level, special.below()));
        observed.add(role(level, special));
        BlockPos cursor = special.above();
        while (role(level, cursor) == StructureShape.Role.POLE) {
            observed.add(StructureShape.Role.POLE);
            cursor = cursor.above();
        }
        observed.add(role(level, cursor));
        return StructureShape.isValid(observed);
    }

    private static StructureShape.Role role(LevelReader level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (state.is(ModBlocks.FLAG_BASE.get())) { return StructureShape.Role.BASE; }
        if (state.is(ModBlocks.FLAG_POLE_SPECIAL.get())) { return StructureShape.Role.SPECIAL; }
        if (state.is(ModBlocks.FLAG_POLE.get())) { return StructureShape.Role.POLE; }
        if (state.is(ModBlocks.FLAG_TOP.get())) { return StructureShape.Role.TOP; }
        // Air, fluid, and every foreign block map to OTHER; none may interrupt the tower.
        return StructureShape.Role.OTHER;
    }
}

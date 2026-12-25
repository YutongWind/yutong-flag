package com.yutong.flag.entity;

import com.yutong.flag.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Common-side construction helper; no client classes are touched. */
public final class FlagEntityFactory {
    private FlagEntityFactory() {
    }

    public static FlagEntity create(ServerLevel level, BlockPos polePos) {
        FlagEntity flag = new FlagEntity(ModEntities.FLAG_ENTITY.get(), level);
        double x = polePos.getX() + 0.5;
        double y = polePos.getY() + 2.0;
        double z = polePos.getZ() + 0.5;
        flag.setPos(x, y, z);
        flag.bindTo(polePos, y);
        return flag;
    }
}

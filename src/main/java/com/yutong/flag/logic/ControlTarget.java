package com.yutong.flag.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.Objects;

/** A core GUI or a handheld panel GUI addressing exactly one flag system. Never trusted as authority by itself. */
public record ControlTarget(ResourceLocation dimension, BlockPos pos, boolean remote) {
    public static final ResourceLocation UNBOUND = new ResourceLocation("yutong_flag", "unbound");

    public ControlTarget {
        dimension = Objects.requireNonNullElse(dimension, UNBOUND);
        pos = Objects.requireNonNullElse(pos, BlockPos.ZERO).immutable();
    }

    public static ControlTarget core(ResourceKey<Level> dimension, BlockPos pos) {
        return new ControlTarget(dimension.location(), pos, false);
    }

    public static ControlTarget panel(ResourceKey<Level> dimension, BlockPos pos) {
        return new ControlTarget(dimension.location(), pos, true);
    }

    public static ControlTarget unboundPanel() { return new ControlTarget(UNBOUND, BlockPos.ZERO, true); }

    public boolean isBound() { return !UNBOUND.equals(this.dimension); }

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(this.dimension);
        buf.writeBlockPos(this.pos);
        buf.writeBoolean(this.remote);
    }

    public static ControlTarget read(FriendlyByteBuf buf) {
        return new ControlTarget(buf.readResourceLocation(), buf.readBlockPos(), buf.readBoolean());
    }
}

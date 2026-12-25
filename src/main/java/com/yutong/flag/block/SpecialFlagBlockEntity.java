package com.yutong.flag.block;

import com.yutong.flag.logic.FlagService;
import com.yutong.flag.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Persistent activation state of a special flagpole. */
public class SpecialFlagBlockEntity extends BlockEntity {
    private boolean activated;

    public SpecialFlagBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPECIAL_FLAG_BE.get(), pos, state);
        this.activated = state.hasProperty(SpecialFlagBlock.ACTIVATED)
                && state.getValue(SpecialFlagBlock.ACTIVATED);
    }

    public boolean isActivated() {
        return this.activated;
    }

    /**
     * Single mutation point for activation. The block entity field, block state
     * property and client appearance are changed together.
     */
    public void setActivated(boolean value) {
        this.activated = value;
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        BlockState current = this.getBlockState();
        if (current.hasProperty(SpecialFlagBlock.ACTIVATED)
                && current.getValue(SpecialFlagBlock.ACTIVATED) != value) {
            this.level.setBlock(this.worldPosition, current.setValue(SpecialFlagBlock.ACTIVATED, value),
                    Block.UPDATE_ALL);
        }
        this.setChanged();
        this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(),
                Block.UPDATE_ALL);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            BlockState current = this.getBlockState();
            if (current.hasProperty(SpecialFlagBlock.ACTIVATED)
                    && current.getValue(SpecialFlagBlock.ACTIVATED) != this.activated) {
                this.level.setBlock(this.worldPosition,
                        current.setValue(SpecialFlagBlock.ACTIVATED, this.activated), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("activated", this.activated);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("activated")) {
            this.activated = tag.getBoolean("activated");
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        this.saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        if (tag.contains("activated")) {
            this.activated = tag.getBoolean("activated");
        }
    }

    /** Called by the block before the block entity is removed from the level. */
    public void onPoleBroken(ServerLevel level) {
        FlagService.removeBoundFlags(level, this.worldPosition);
    }
}

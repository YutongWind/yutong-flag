package com.yutong.flag.block;

import com.yutong.flag.logic.FlagConsoleInputs;
import com.yutong.flag.logic.FlagRecord;
import com.yutong.flag.logic.FlagRedstoneAction;
import com.yutong.flag.logic.FlagRedstoneNbt;
import com.yutong.flag.logic.FlagRedstoneRule;
import com.yutong.flag.logic.FlagRedstoneSampling;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.registry.ModBlockEntities;
import com.yutong.flag.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The complete flag system lives in this one core block. A saved record is the
 * system's identity; there is no activation flag or structural requirement.
 */
public class SpecialFlagBlockEntity extends BlockEntity {
    @Nullable private FlagRecord record;
    private FlagRedstoneRule rule = FlagRedstoneRule.NONE;
    private FlagConsoleInputs motionInputs = FlagConsoleInputs.DEFAULT;
    private boolean powerInitialized;
    private int lastPower;

    public SpecialFlagBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPECIAL_FLAG_BE.get(), pos, state);
    }

    /** A placed core with a valid saved record is a live system; no star or activation step exists. */
    public boolean isActivated() { return this.record != null; }
    @Nullable public FlagRecord getRecord() { return this.record; }
    public FlagRedstoneRule getRedstoneRule() { return this.rule; }
    public FlagConsoleInputs getMotionInputs() { return this.motionInputs; }

    /** Remember the inputs only after a manual move was accepted by the flag entity. */
    public void setMotionInputs(double distance, double duration, boolean up) {
        FlagConsoleInputs value = new FlagConsoleInputs(distance, duration, up);
        if (!value.equals(this.motionInputs)) {
            this.motionInputs = value;
            this.setChanged();
        }
    }

    public void setRecord(@Nullable FlagRecord value) {
        boolean wasInactive = this.record == null;
        this.record = value;
        if (wasInactive && value != null) {
            this.powerInitialized = false;
            this.lastPower = 0;
        }
        this.setChanged();
    }

    public void setRedstoneRule(FlagRedstoneRule value) {
        this.rule = value == null ? FlagRedstoneRule.NONE : value;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Clear the complete logical system. Used when the core itself is destroyed or its saved identity is corrupt. */
    public void resetFlagData() {
        this.record = null;
        this.rule = FlagRedstoneRule.NONE;
        this.motionInputs = FlagConsoleInputs.DEFAULT;
        this.powerInitialized = false;
        this.lastPower = 0;
        this.setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel server) {
            // The state property is retained only so older blockstate resources and worlds stay readable.
            BlockState current = this.getBlockState();
            if (current.hasProperty(SpecialFlagBlock.ACTIVATED) && !current.getValue(SpecialFlagBlock.ACTIVATED)) {
                this.level.setBlock(this.worldPosition, current.setValue(SpecialFlagBlock.ACTIVATED, true), Block.UPDATE_ALL);
            }
            FlagService.onCoreLoaded(server, this);
        }
    }

    /**
     * Sample this core's six sides and, when a flag base is directly below,
     * that base's six sides (plus the block below the base) as a second input.
     * The shaft and finial are only decoration and never contribute.
     */
    public static int measurePower(Level level, BlockPos core) {
        int corePower = surroundingPower(level, core);
        BlockPos base = core.below();
        if (!level.getBlockState(base).is(ModBlocks.FLAG_BASE.get())) {
            return FlagRedstoneSampling.linkedPower(corePower, 0);
        }
        BlockPos belowBase = base.below();
        int belowPower = Math.max(level.getSignal(belowBase, Direction.UP),
                level.getDirectSignal(belowBase, Direction.UP));
        int basePower = FlagRedstoneSampling.basePower(surroundingPower(level, base), belowPower);
        return FlagRedstoneSampling.linkedPower(corePower, basePower);
    }

    private static int surroundingPower(Level level, BlockPos cell) {
        int maximum = 0;
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = cell.relative(direction);
            maximum = Math.max(maximum, level.getSignal(neighbor, direction));
            maximum = Math.max(maximum, level.getDirectSignal(neighbor, direction));
        }
        return maximum;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SpecialFlagBlockEntity pole) {
        if (!(level instanceof ServerLevel server)) { return; }
        if (pole.record == null) {
            pole.powerInitialized = false;
            return;
        }
        if (!FlagService.isCoreStillValid(server, pos, pole)) {
            FlagService.invalidateCore(server, pole, "core block no longer matches its saved system");
            return;
        }
        int power = measurePower(level, pos);
        if (!pole.powerInitialized) {
            // First tick after placement/load only records a baseline; existing power never replays an edge.
            pole.lastPower = power;
            pole.powerInitialized = true;
            return;
        }
        if (power == pole.lastPower) { return; }
        int previous = pole.lastPower;
        pole.lastPower = power;
        FlagRedstoneAction action = pole.rule.triggeredAction(previous, power);
        if (!action.isMotion()) { return; }
        FlagService.runRedstoneAction(server, pole, action, pole.rule.triggeredEdge(previous, power));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        // Kept as a compatibility marker only. New code derives liveness from FlagSystem itself.
        tag.putBoolean("activated", this.record != null);
        if (this.record != null) { tag.put("FlagSystem", this.record.save()); }
        if (!FlagRedstoneRule.NONE.equals(this.rule)) { tag.put("RedstoneRule", FlagRedstoneNbt.save(this.rule)); }
        CompoundTag inputs = new CompoundTag();
        inputs.putDouble("distance", this.motionInputs.distance());
        inputs.putDouble("duration", this.motionInputs.duration());
        inputs.putBoolean("up", this.motionInputs.up());
        tag.put("MotionInputs", inputs);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.record = tag.contains("FlagSystem", net.minecraft.nbt.Tag.TAG_COMPOUND)
                ? FlagRecord.load(tag.getCompound("FlagSystem")) : null;
        this.rule = tag.contains("RedstoneRule", net.minecraft.nbt.Tag.TAG_COMPOUND)
                ? FlagRedstoneNbt.load(tag.getCompound("RedstoneRule")) : FlagRedstoneRule.NONE;
        this.motionInputs = FlagConsoleInputs.DEFAULT;
        if (tag.contains("MotionInputs", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag inputs = tag.getCompound("MotionInputs");
            this.motionInputs = new FlagConsoleInputs(inputs.getDouble("distance"), inputs.getDouble("duration"), inputs.getBoolean("up"));
        }
        this.powerInitialized = false;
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

    /** Called while the block is being removed, before the block entity itself is discarded. */
    public void onPoleBroken(ServerLevel level) {
        FlagService.onCoreRemoved(level, this);
    }
}

package com.yutong.flag.block;

import com.yutong.flag.logic.FlagRecord;
import com.yutong.flag.logic.FlagConsoleInputs;
import com.yutong.flag.logic.FlagRedstoneAction;
import com.yutong.flag.logic.FlagRedstoneRule;
import com.yutong.flag.logic.FlagRedstoneNbt;
import com.yutong.flag.logic.FlagRedstoneSampling;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.registry.ModBlockEntities;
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

/** One core owns its complete flag record and redstone rule. There is no shared per-flag world record. */
public class SpecialFlagBlockEntity extends BlockEntity {
    private boolean activated;
    @Nullable private FlagRecord record;
    private FlagRedstoneRule rule = FlagRedstoneRule.NONE;
    private FlagConsoleInputs motionInputs = FlagConsoleInputs.DEFAULT;
    private boolean powerInitialized;
    private int lastPower;

    public SpecialFlagBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPECIAL_FLAG_BE.get(), pos, state);
        this.activated = state.hasProperty(SpecialFlagBlock.ACTIVATED)
                && state.getValue(SpecialFlagBlock.ACTIVATED);
    }

    public boolean isActivated() { return this.activated; }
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
        this.record = value;
        this.setChanged();
    }

    public void setRedstoneRule(FlagRedstoneRule value) {
        this.rule = value == null ? FlagRedstoneRule.NONE : value;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Single mutation point for activation: field, block property and clients change together. */
    public void setActivated(boolean value) {
        this.activated = value;
        if (this.level == null || this.level.isClientSide) { return; }
        BlockState current = this.getBlockState();
        if (current.hasProperty(SpecialFlagBlock.ACTIVATED) && current.getValue(SpecialFlagBlock.ACTIVATED) != value) {
            this.level.setBlock(this.worldPosition, current.setValue(SpecialFlagBlock.ACTIVATED, value), Block.UPDATE_ALL);
        }
        this.setChanged();
        this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
    }

    /** Clear the complete logical system; used both for destruction and for resetting an invalidated tower. */
    public void resetFlagData(boolean deactivate) {
        this.record = null;
        this.rule = FlagRedstoneRule.NONE;
        this.motionInputs = FlagConsoleInputs.DEFAULT;
        this.powerInitialized = false;
        this.lastPower = 0;
        if (deactivate) { this.setActivated(false); } else { this.setChanged(); }
    }

    public void clearAfterRemoval() {
        this.record = null;
        this.rule = FlagRedstoneRule.NONE;
        this.motionInputs = FlagConsoleInputs.DEFAULT;
        this.activated = false;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel server) {
            BlockState current = this.getBlockState();
            if (current.hasProperty(SpecialFlagBlock.ACTIVATED) && current.getValue(SpecialFlagBlock.ACTIVATED) != this.activated) {
                this.level.setBlock(this.worldPosition, current.setValue(SpecialFlagBlock.ACTIVATED, this.activated), Block.UPDATE_ALL);
            }
            FlagService.onCoreLoaded(server, this);
        }
    }

    /** Samples the whole tower, not only the core cell. A signal on any attached structural piece counts once. */
    public static int measurePower(Level level, BlockPos core) {
        int maximum = 0;
        int x = core.getX();
        int z = core.getZ();
        int y = core.getY() - 1;
        // The underside of the base is a dedicated input. Probe it upwards so wire
        // directly beneath the base reports its power instead of its DOWN output (zero).
        BlockPos base = new BlockPos(x, y, z);
        int belowPower = Math.max(level.getSignal(base.below(), Direction.UP),
                level.getDirectSignal(base.below(), Direction.UP));
        maximum = Math.max(maximum, FlagRedstoneSampling.basePower(cellPower(level, base), belowPower));
        maximum = Math.max(maximum, cellPower(level, core));
        y = core.getY() + 1;
        while (level.getBlockState(new BlockPos(x, y, z)).is(com.yutong.flag.registry.ModBlocks.FLAG_POLE.get())) {
            maximum = Math.max(maximum, cellPower(level, new BlockPos(x, y, z)));
            y++;
        }
        maximum = Math.max(maximum, cellPower(level, new BlockPos(x, y, z)));
        return maximum;
    }

    private static int cellPower(Level level, BlockPos cell) {
        int maximum = 0;
        for (Direction direction : Direction.values()) {
            // Query the block next to this tower piece, not the piece itself. Its
            // output toward the tower is the input signal for this cell.
            BlockPos neighbor = cell.relative(direction);
            maximum = Math.max(maximum, level.getSignal(neighbor, direction));
            maximum = Math.max(maximum, level.getDirectSignal(neighbor, direction));
        }
        return maximum;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SpecialFlagBlockEntity pole) {
        if (!(level instanceof ServerLevel server)) { return; }
        if (!pole.activated || pole.record == null) {
            // An inactive tower has no input history. Once activated, the first tick
            // samples the current signal as a baseline and never replays it as an edge.
            pole.powerInitialized = false;
            return;
        }
        if (!FlagService.isCoreStillValid(server, pos, pole)) {
            FlagService.invalidateCore(server, pole, "redstone tick found an invalid structure");
            return;
        }
        int power = measurePower(level, pos);
        if (!pole.powerInitialized) {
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
        tag.putBoolean("activated", this.activated);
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
        if (tag.contains("activated")) { this.activated = tag.getBoolean("activated"); }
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

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        if (tag.contains("activated")) { this.activated = tag.getBoolean("activated"); }
    }

    /** Called while the block is being removed, before the block entity itself is discarded. */
    public void onPoleBroken(ServerLevel level) {
        FlagService.onCoreRemoved(level, this);
    }
}

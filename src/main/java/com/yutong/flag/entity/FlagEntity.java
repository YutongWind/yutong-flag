package com.yutong.flag.entity;

import com.yutong.flag.logic.FlagMotion;
import com.yutong.flag.logic.FlagRecord;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.FlagSymmetry;
import com.yutong.flag.logic.FlagWorldViews;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Persistent visual flag. Only the server advances motion; image and transform are entity-synced to clients. */
public class FlagEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_IMAGE = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_OX = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_OY = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_OZ = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SCALE = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ROLL = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_WAVE_AMPLITUDE = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SYMMETRY = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Direction> DATA_FACING = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Integer> DATA_ANIMATION_REVISION = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ANIMATION_MOVING = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> DATA_ANIMATION_START_Y = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DATA_ANIMATION_TARGET_Y = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_ANIMATION_TICKS = SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.INT);

    private int boundX; private int boundY; private int boundZ; private boolean hasBinding;
    private double targetY; private double moveSpeed; private int moveTicksRemaining; private boolean isMoving; private double defaultY;
    /** Start/total ticks of the current server plan, used only to describe interpolation to clients. */
    private double animationStartY; private int animationTotalTicks; private int animationRevision;

    // Client-only visual sampling state. These fields never alter the authoritative entity position.
    private boolean clientAnimationInitialized;
    private int clientAnimationRevision;
    private boolean clientAnimationMoving;
    private double clientAnimationFromY;
    private double clientAnimationToY;
    private int clientAnimationTicks;
    private long clientAnimationStartNanos;

    public FlagEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    public void bindTo(BlockPos polePos, double initialY) {
        this.boundX = polePos.getX(); this.boundY = polePos.getY(); this.boundZ = polePos.getZ();
        this.hasBinding = true; this.targetY = initialY; this.moveSpeed = 0.0;
        this.moveTicksRemaining = 0; this.isMoving = false; this.defaultY = initialY;
        this.animationStartY = initialY; this.animationTotalTicks = 0;
        this.publishAnimationState();
    }

    public boolean isBoundTo(BlockPos pos) {
        return this.hasBinding && this.boundX == pos.getX() && this.boundY == pos.getY() && this.boundZ == pos.getZ();
    }
    public double getTargetY() { return this.targetY; }
    public double getMoveSpeed() { return this.moveSpeed; }
    public int getMoveTicksRemaining() { return this.moveTicksRemaining; }
    public boolean isMoving() { return this.isMoving; }
    public double getDefaultY() { return this.defaultY; }

    /** Server-side application of the saved record to synced appearance data. */
    public void applyAppearance(FlagRecord record) {
        FlagTransform t = record.transform();
        this.entityData.set(DATA_IMAGE, record.imageId());
        this.setFacing(record.facing());
        this.setTransform(t);
    }

    public void setFacing(Direction facing) {
        this.entityData.set(DATA_FACING, facing != null && facing.getAxis().isHorizontal() ? facing : Direction.NORTH);
    }

    public Direction getFacing() { return this.entityData.get(DATA_FACING); }

    public void setTransform(FlagTransform t) {
        this.entityData.set(DATA_OX, t.offsetX()); this.entityData.set(DATA_OY, t.offsetY()); this.entityData.set(DATA_OZ, t.offsetZ());
        this.entityData.set(DATA_SCALE, t.scale()); this.entityData.set(DATA_YAW, t.yaw());
        this.entityData.set(DATA_PITCH, t.pitch()); this.entityData.set(DATA_ROLL, t.roll());
        this.entityData.set(DATA_WAVE_AMPLITUDE, (float) com.yutong.flag.logic.FlagSoftWave.safeAmplitude(t.waveAmplitude()));
        this.entityData.set(DATA_SYMMETRY, t.symmetry().id());
    }

    public String getImageId() { return this.entityData.get(DATA_IMAGE); }
    public float getOffsetX() { return this.entityData.get(DATA_OX); }
    public float getOffsetY() { return this.entityData.get(DATA_OY); }
    public float getOffsetZ() { return this.entityData.get(DATA_OZ); }
    public float getScale() { return this.entityData.get(DATA_SCALE); }
    public float getYaw() { return this.entityData.get(DATA_YAW); }
    public float getPitch() { return this.entityData.get(DATA_PITCH); }
    public float getRoll() { return this.entityData.get(DATA_ROLL); }
    public float getWaveAmplitude() { return this.entityData.get(DATA_WAVE_AMPLITUDE); }
    public FlagSymmetry getSymmetry() { return FlagSymmetry.fromId(this.entityData.get(DATA_SYMMETRY)); }

    public void startMove(FlagMotion.MovePlan plan) {
        this.animationStartY = this.getY();
        this.animationTotalTicks = plan.totalTicks();
        this.targetY = plan.targetY(); this.moveSpeed = plan.moveSpeed();
        this.moveTicksRemaining = plan.totalTicks(); this.isMoving = true;
        this.publishAnimationState();
    }
    public void stopMove() {
        this.targetY = this.getY();
        this.animationStartY = this.targetY; this.animationTotalTicks = 0;
        this.moveSpeed = 0.0; this.moveTicksRemaining = 0; this.isMoving = false;
        this.publishAnimationState();
    }
    public void resetMove() {
        this.setPos(this.getX(), this.defaultY, this.getZ());
        this.targetY = this.defaultY; this.moveSpeed = 0.0; this.moveTicksRemaining = 0; this.isMoving = false;
        this.animationStartY = this.defaultY; this.animationTotalTicks = 0;
        this.publishAnimationState();
    }

    /**
     * Publish only the plan (start, target, duration and a revision), never a
     * stream of coordinates. Revision changes mark start/stop/reset/completion.
     */
    private void publishAnimationState() {
        this.animationRevision++;
        this.entityData.set(DATA_ANIMATION_REVISION, this.animationRevision);
        this.entityData.set(DATA_ANIMATION_MOVING, this.isMoving);
        this.entityData.set(DATA_ANIMATION_START_Y, Double.doubleToLongBits(this.animationStartY));
        this.entityData.set(DATA_ANIMATION_TARGET_Y, Double.doubleToLongBits(this.targetY));
        this.entityData.set(DATA_ANIMATION_TICKS, this.animationTotalTicks);
    }

    /** Client renderer only: exactly linear interpolation over the server-authorized plan. */
    public double getRenderY(float partialTicks) {
        if (this.level() == null || !this.level().isClientSide) { return this.getY(); }
        long now = System.nanoTime();
        int syncedRevision = this.entityData.get(DATA_ANIMATION_REVISION);
        if (!this.clientAnimationInitialized || this.clientAnimationRevision != syncedRevision) {
            this.clientAnimationRevision = syncedRevision;
            this.clientAnimationMoving = this.entityData.get(DATA_ANIMATION_MOVING);
            double planStartY = Double.longBitsToDouble(this.entityData.get(DATA_ANIMATION_START_Y));
            this.clientAnimationToY = Double.longBitsToDouble(this.entityData.get(DATA_ANIMATION_TARGET_Y));
            this.clientAnimationTicks = this.entityData.get(DATA_ANIMATION_TICKS);
            // Anchor at the authoritative position carried by the packet that
            // introduced this revision. A player joining (or a tracker reload)
            // can first observe a move halfway through; never replay its old start.
            this.clientAnimationFromY = this.getY();
            double plannedDistance = this.clientAnimationToY - planStartY;
            if (this.clientAnimationMoving && this.clientAnimationTicks > 0
                    && Double.isFinite(plannedDistance) && plannedDistance != 0.0D) {
                double progress = (this.clientAnimationFromY - planStartY) / plannedDistance;
                progress = Math.max(0.0D, Math.min(1.0D, progress));
                this.clientAnimationTicks = (int) Math.round(this.clientAnimationTicks * (1.0D - progress));
            }
            this.clientAnimationStartNanos = now;
            this.clientAnimationInitialized = true;
        }
        if (!this.clientAnimationMoving) { return this.clientAnimationToY; }
        double elapsedTicks = (now - this.clientAnimationStartNanos)
                / (1_000_000_000.0D / FlagMotion.TICKS_PER_SECOND);
        return FlagMotion.sampleY(this.clientAnimationFromY, this.clientAnimationToY,
                this.clientAnimationTicks, elapsedTicks);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !this.isMoving) { return; }
        if (this.moveTicksRemaining <= 0) {
            this.isMoving = false; this.moveSpeed = 0.0; this.moveTicksRemaining = 0;
            this.animationStartY = this.getY(); this.animationTotalTicks = 0;
            this.publishAnimationState();
            this.refreshWorldView();
            return;
        }
        FlagMotion.StepResult step = FlagMotion.step(this.getY(), this.targetY, this.moveSpeed, this.moveTicksRemaining);
        this.setPos(this.getX(), step.newY(), this.getZ());
        this.moveTicksRemaining = step.remainingTicks();
        if (!step.moving()) {
            this.isMoving = false; this.moveSpeed = 0.0; this.moveTicksRemaining = 0;
            this.animationStartY = this.targetY; this.animationTotalTicks = 0;
            this.publishAnimationState();
            this.refreshWorldView();
        }
    }

    /** Settled motion is broadcast once; per-tick movement is interpolated from the plan on each client. */
    private void refreshWorldView() {
        if (this.level() instanceof ServerLevel serverLevel && this.hasBinding) {
            FlagWorldViews.refreshAndBroadcast(serverLevel, new BlockPos(this.boundX, this.boundY, this.boundZ));
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_IMAGE, "");
        this.entityData.define(DATA_OX, 0.0F); this.entityData.define(DATA_OY, 0.0F); this.entityData.define(DATA_OZ, 0.0F);
        this.entityData.define(DATA_SCALE, 1.0F); this.entityData.define(DATA_YAW, 0.0F);
        this.entityData.define(DATA_PITCH, 0.0F); this.entityData.define(DATA_ROLL, 0.0F);
        this.entityData.define(DATA_WAVE_AMPLITUDE, 1.0F);
        this.entityData.define(DATA_SYMMETRY, FlagSymmetry.NONE.id());
        this.entityData.define(DATA_FACING, Direction.NORTH);
        this.entityData.define(DATA_ANIMATION_REVISION, 0);
        this.entityData.define(DATA_ANIMATION_MOVING, false);
        this.entityData.define(DATA_ANIMATION_START_Y, 0L);
        this.entityData.define(DATA_ANIMATION_TARGET_Y, 0L);
        this.entityData.define(DATA_ANIMATION_TICKS, 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.hasBinding = tag.contains("boundX") && tag.contains("boundY") && tag.contains("boundZ");
        this.boundX = tag.getInt("boundX"); this.boundY = tag.getInt("boundY"); this.boundZ = tag.getInt("boundZ");
        this.targetY = tag.getDouble("targetY"); this.moveSpeed = tag.getDouble("moveSpeed");
        this.moveTicksRemaining = tag.getInt("moveTicksRemaining"); this.isMoving = tag.getBoolean("isMoving");
        this.defaultY = tag.getDouble("defaultY");
        // A chunk can unload mid-move. Resume the visual segment from the saved
        // current position over the remaining ticks rather than replaying the plan.
        this.animationStartY = this.isMoving ? this.getY() : this.targetY;
        this.animationTotalTicks = this.isMoving ? Math.max(0, this.moveTicksRemaining) : 0;
        this.publishAnimationState();
        this.entityData.set(DATA_IMAGE, tag.getString("image"));
        // Persist the orientation for chunk reloads before any appearance resync.
        // Older entities without this tag retain their original north-facing art.
        this.setFacing(Direction.byName(tag.getString("facing")));
        this.entityData.set(DATA_OX, tag.getFloat("offsetX")); this.entityData.set(DATA_OY, tag.getFloat("offsetY")); this.entityData.set(DATA_OZ, tag.getFloat("offsetZ"));
        this.entityData.set(DATA_SCALE, tag.contains("scale") ? tag.getFloat("scale") : 1.0F);
        this.entityData.set(DATA_YAW, tag.getFloat("yaw")); this.entityData.set(DATA_PITCH, tag.getFloat("pitch")); this.entityData.set(DATA_ROLL, tag.getFloat("roll"));
        this.entityData.set(DATA_WAVE_AMPLITUDE, (float) com.yutong.flag.logic.FlagSoftWave.safeAmplitude(
                tag.contains("waveAmplitude") ? tag.getFloat("waveAmplitude") : 1.0F));
        this.entityData.set(DATA_SYMMETRY, FlagSymmetry.fromId(tag.getInt("symmetry")).id());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("boundX", this.boundX); tag.putInt("boundY", this.boundY); tag.putInt("boundZ", this.boundZ);
        tag.putDouble("targetY", this.targetY); tag.putDouble("moveSpeed", this.moveSpeed);
        tag.putInt("moveTicksRemaining", this.moveTicksRemaining); tag.putBoolean("isMoving", this.isMoving);
        tag.putDouble("defaultY", this.defaultY);
        tag.putString("image", this.getImageId());
        tag.putString("facing", this.getFacing().getName());
        tag.putFloat("offsetX", this.getOffsetX()); tag.putFloat("offsetY", this.getOffsetY()); tag.putFloat("offsetZ", this.getOffsetZ());
        tag.putFloat("scale", this.getScale()); tag.putFloat("yaw", this.getYaw()); tag.putFloat("pitch", this.getPitch()); tag.putFloat("roll", this.getRoll());
        tag.putFloat("waveAmplitude", this.getWaveAmplitude());
        tag.putInt("symmetry", this.getSymmetry().id());
    }

    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isPickable() { return false; }
    /**
     * Conservative world-space bounds for frustum culling. The server does not need the
     * image aspect ratio: the stored long edge is configurable up to 2048 px, so the
     * widest possible quad is 1.5 * 2048 blocks before scaling.
     */
    private AABB visualBounds() {
        double scale = this.getScale();
        if (!Double.isFinite(scale) || scale <= 0.0D) { scale = 1.0D; }
        double ox = Double.isFinite(this.getOffsetX()) ? this.getOffsetX() : 0.0D;
        double oy = Double.isFinite(this.getOffsetY()) ? this.getOffsetY() : 0.0D;
        double oz = Double.isFinite(this.getOffsetZ()) ? this.getOffsetZ() : 0.0D;
        // r09 cloth is anchored at the mast/top origin instead of centred, and
        // yaw/pitch/roll pivot there too. A ball around that pivot therefore
        // covers every rotation; offsets translate the whole ball in world axes.
        double maxWidthBeforeScale = 1.5D * 2048.0D;
        double radius = Math.sqrt(maxWidthBeforeScale * maxWidthBeforeScale + 1.5D * 1.5D) * scale;
        double cx = this.getX() + ox;
        double cy = this.getY() + oy;
        double cz = this.getZ() + oz;
        return new AABB(cx - radius, cy - radius, cz - radius, cx + radius, cy + radius, cz + radius);
    }

    @Override public AABB getBoundingBoxForCulling() { return this.visualBounds(); }
    @Override public boolean shouldRenderAtSqrDistance(double distanceSqr) { return true; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isPushable() { return false; }
}

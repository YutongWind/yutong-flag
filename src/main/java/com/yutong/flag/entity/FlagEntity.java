package com.yutong.flag.entity;

import com.yutong.flag.logic.FlagMotion;
import com.yutong.flag.logic.FlagMotionRenderSampler;
import com.yutong.flag.logic.FlagRecord;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.FlagSymmetry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.Optional;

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
    // The renderer's ownership guard runs on the client. The core position must
    // therefore be entity-synced data, not a server-only field filled from NBT.
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_BOUND_POS =
            SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Boolean> DATA_VISIBLE =
            SynchedEntityData.defineId(FlagEntity.class, EntityDataSerializers.BOOLEAN);

    private double targetY; private double moveSpeed; private int moveTicksRemaining; private boolean isMoving; private double defaultY;
    /** Start/total ticks of the current server plan, used only to describe interpolation to clients. */
    private double animationStartY; private int animationTotalTicks; private int animationRevision;
    /** Client render thread only; never alters the server-authoritative position or motion plan. */
    private final FlagMotionRenderSampler clientRenderSampler = new FlagMotionRenderSampler();

    public FlagEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    public void bindTo(BlockPos polePos, double initialY) {
        this.entityData.set(DATA_BOUND_POS, Optional.of(polePos.immutable()));
        this.targetY = initialY; this.moveSpeed = 0.0;
        this.moveTicksRemaining = 0; this.isMoving = false; this.defaultY = initialY;
        this.animationStartY = initialY; this.animationTotalTicks = 0;
        this.publishAnimationState();
    }

    public boolean isBoundTo(BlockPos pos) {
        Optional<BlockPos> bound = this.entityData.get(DATA_BOUND_POS);
        return bound.isPresent() && bound.get().equals(pos);
    }

    /** The core position this visual belongs to, or null for an unbound/orphan entity. */
    public @org.jetbrains.annotations.Nullable BlockPos getBoundPos() {
        return this.entityData.get(DATA_BOUND_POS).orElse(null);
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
        this.entityData.set(DATA_VISIBLE, record.isVisible());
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
    /** Client renderers must check this before resolving a texture or submitting vertices or shadow. */
    public boolean isVisible() { return this.entityData.get(DATA_VISIBLE); }

    /** Vanilla's separate shadow pass also checks isInvisible(); hidden must suppress both. */
    @Override
    public boolean isInvisible() { return super.isInvisible() || !this.isVisible(); }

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

    /** Capture the complete authoritative plan so an operator undo resumes the exact remainder. */
    public com.yutong.flag.logic.FlagMotionState captureMotionState() {
        return new com.yutong.flag.logic.FlagMotionState(this.getY(), this.targetY, this.moveSpeed,
                this.moveTicksRemaining, this.isMoving, this.defaultY);
    }

    /** Restore a captured plan on the server and notify clients as one new animation revision. */
    public void restoreMotionState(com.yutong.flag.logic.FlagMotionState state) {
        this.setPos(this.getX(), state.y(), this.getZ());
        this.targetY = state.targetY();
        this.moveSpeed = state.speed();
        this.moveTicksRemaining = state.ticksRemaining();
        this.isMoving = state.moving();
        this.defaultY = state.defaultY();
        this.animationStartY = state.y();
        this.animationTotalTicks = state.moving() ? state.ticksRemaining() : 0;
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

    /** Client-only continuous sampling of the synced authoritative move plan. */
    public double getRenderY(float partialTicks) {
        double vanillaY = this.getPosition(partialTicks).y;
        if (this.level() == null || !this.level().isClientSide) {
            return vanillaY;
        }
        return this.clientRenderSampler.sample(
                this.entityData.get(DATA_ANIMATION_REVISION),
                this.entityData.get(DATA_ANIMATION_MOVING),
                Double.longBitsToDouble(this.entityData.get(DATA_ANIMATION_START_Y)),
                Double.longBitsToDouble(this.entityData.get(DATA_ANIMATION_TARGET_Y)),
                this.entityData.get(DATA_ANIMATION_TICKS),
                vanillaY,
                System.nanoTime());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !this.isMoving) { return; }
        if (this.moveTicksRemaining <= 0) {
            this.isMoving = false; this.moveSpeed = 0.0; this.moveTicksRemaining = 0;
            this.animationStartY = this.getY(); this.animationTotalTicks = 0;
            this.publishAnimationState();
            return;
        }
        FlagMotion.StepResult step = FlagMotion.step(this.getY(), this.targetY, this.moveSpeed, this.moveTicksRemaining);
        this.setPos(this.getX(), step.newY(), this.getZ());
        this.moveTicksRemaining = step.remainingTicks();
        if (!step.moving()) {
            this.isMoving = false; this.moveSpeed = 0.0; this.moveTicksRemaining = 0;
            this.animationStartY = this.targetY; this.animationTotalTicks = 0;
            this.publishAnimationState();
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
        this.entityData.define(DATA_BOUND_POS, Optional.empty());
        this.entityData.define(DATA_VISIBLE, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_BOUND_POS, tag.contains("boundX") && tag.contains("boundY") && tag.contains("boundZ")
                ? Optional.of(new BlockPos(tag.getInt("boundX"), tag.getInt("boundY"), tag.getInt("boundZ")))
                : Optional.empty());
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
        this.entityData.set(DATA_VISIBLE, tag.getBoolean("visible"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        BlockPos bound = this.getBoundPos();
        if (bound != null) {
            tag.putInt("boundX", bound.getX()); tag.putInt("boundY", bound.getY()); tag.putInt("boundZ", bound.getZ());
        }
        tag.putDouble("targetY", this.targetY); tag.putDouble("moveSpeed", this.moveSpeed);
        tag.putInt("moveTicksRemaining", this.moveTicksRemaining); tag.putBoolean("isMoving", this.isMoving);
        tag.putDouble("defaultY", this.defaultY);
        tag.putString("image", this.getImageId());
        tag.putString("facing", this.getFacing().getName());
        tag.putFloat("offsetX", this.getOffsetX()); tag.putFloat("offsetY", this.getOffsetY()); tag.putFloat("offsetZ", this.getOffsetZ());
        tag.putFloat("scale", this.getScale()); tag.putFloat("yaw", this.getYaw()); tag.putFloat("pitch", this.getPitch()); tag.putFloat("roll", this.getRoll());
        tag.putFloat("waveAmplitude", this.getWaveAmplitude());
        tag.putInt("symmetry", this.getSymmetry().id());
        tag.putBoolean("visible", this.isVisible());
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
    // Keep vanilla's distance/viewScale check and entity tracking; there is no forced far rendering.
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isPushable() { return false; }
}

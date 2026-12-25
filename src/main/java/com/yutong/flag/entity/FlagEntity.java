package com.yutong.flag.entity;

import com.yutong.flag.logic.FlagMotion;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Persistent, purely visual plane flag. Position is its top hanging point.
 * Only the integrated/dedicated server advances movement; the client receives
 * vanilla entity position updates.
 */
public class FlagEntity extends Entity {
    private int boundX;
    private int boundY;
    private int boundZ;
    private boolean hasBinding;
    private double targetY;
    private double moveSpeed;
    private int moveTicksRemaining;
    private boolean isMoving;
    private double defaultY;

    public FlagEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    /** Writes the binding and initial motion fields. Call after positioning. */
    public void bindTo(BlockPos polePos, double initialY) {
        this.boundX = polePos.getX();
        this.boundY = polePos.getY();
        this.boundZ = polePos.getZ();
        this.hasBinding = true;
        this.targetY = initialY;
        this.moveSpeed = 0.0;
        this.moveTicksRemaining = 0;
        this.isMoving = false;
        this.defaultY = initialY;
    }

    public boolean isBoundTo(BlockPos pos) {
        return this.hasBinding && this.boundX == pos.getX() && this.boundY == pos.getY()
                && this.boundZ == pos.getZ();
    }

    public double getTargetY() {
        return this.targetY;
    }

    public double getMoveSpeed() {
        return this.moveSpeed;
    }

    public int getMoveTicksRemaining() {
        return this.moveTicksRemaining;
    }

    public boolean isMoving() {
        return this.isMoving;
    }

    public double getDefaultY() {
        return this.defaultY;
    }

    /** Applies an already validated move plan. A newer request replaces any old one. */
    public void startMove(FlagMotion.MovePlan plan) {
        this.targetY = plan.targetY();
        this.moveSpeed = plan.moveSpeed();
        this.moveTicksRemaining = plan.totalTicks();
        this.isMoving = true;
    }

    public void stopMove() {
        this.targetY = this.getY();
        this.moveSpeed = 0.0;
        this.moveTicksRemaining = 0;
        this.isMoving = false;
    }

    public void resetMove() {
        this.setPos(this.getX(), this.defaultY, this.getZ());
        this.targetY = this.defaultY;
        this.moveSpeed = 0.0;
        this.moveTicksRemaining = 0;
        this.isMoving = false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !this.isMoving) {
            return;
        }
        if (this.moveTicksRemaining <= 0) {
            this.isMoving = false;
            this.moveSpeed = 0.0;
            this.moveTicksRemaining = 0;
            return;
        }
        FlagMotion.StepResult step = FlagMotion.step(this.getY(), this.targetY, this.moveSpeed,
                this.moveTicksRemaining);
        this.setPos(this.getX(), step.newY(), this.getZ());
        this.moveTicksRemaining = step.remainingTicks();
        if (!step.moving()) {
            this.isMoving = false;
            this.moveSpeed = 0.0;
        }
    }

    @Override
    protected void defineSynchedData() {
        // Position, rotation and entity identity use vanilla entity sync.
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.hasBinding = tag.contains("boundX") && tag.contains("boundY") && tag.contains("boundZ");
        this.boundX = tag.getInt("boundX");
        this.boundY = tag.getInt("boundY");
        this.boundZ = tag.getInt("boundZ");
        this.targetY = tag.getDouble("targetY");
        this.moveSpeed = tag.getDouble("moveSpeed");
        this.moveTicksRemaining = tag.getInt("moveTicksRemaining");
        this.isMoving = tag.getBoolean("isMoving");
        this.defaultY = tag.getDouble("defaultY");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("boundX", this.boundX);
        tag.putInt("boundY", this.boundY);
        tag.putInt("boundZ", this.boundZ);
        tag.putDouble("targetY", this.targetY);
        tag.putDouble("moveSpeed", this.moveSpeed);
        tag.putInt("moveTicksRemaining", this.moveTicksRemaining);
        tag.putBoolean("isMoving", this.isMoving);
        tag.putDouble("defaultY", this.defaultY);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        return distanceSqr < 64.0 * 64.0;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}

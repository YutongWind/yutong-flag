package com.yutong.flag.logic;

/**
 * Client-only display clock for an authoritative flag-move plan.
 *
 * <p>The server still advances the entity position and owns the target. Position
 * packets are quantized and may be held back by vanilla for slow movement, so
 * they are only used to anchor a newly observed revision. Between revisions the
 * rendered height advances with monotonic time, independently of render FPS,
 * packet arrival jitter and the fixed-point position codec.</p>
 *
 * <p>No Minecraft types are used here so all timing edge cases are deterministic
 * in the pure JVM tests.</p>
 */
public final class FlagMotionRenderSampler {
    private static final double NANOS_PER_TICK = 1_000_000_000.0D / FlagMotion.TICKS_PER_SECOND;

    private boolean initialized;
    private int revision;
    private boolean moving;
    private double fromY;
    private double toY;
    private double remainingTicks;
    private long anchorNanos;

    /**
     * Returns the cloth height for this render frame.
     *
     * @param revision        server-side animation revision; zero is the unsynchronized default
     * @param moving          whether the server plan is currently in progress
     * @param planStartY      server height at the start of this plan
     * @param targetY         authoritative destination
     * @param totalTicks      duration of the complete server plan
     * @param authoritativeY  vanilla's position sample when this revision is first observed
     * @param nowNanos        monotonic timestamp, such as {@link System#nanoTime()}
     */
    public double sample(int revision, boolean moving, double planStartY, double targetY, int totalTicks,
                         double authoritativeY, long nowNanos) {
        // Before the synced plan exists, never use the data accessor defaults
        // (notably targetY=0) as a real flag height.
        if (revision == 0) {
            return authoritativeY;
        }
        if (!this.initialized || this.revision != revision) {
            this.initialized = true;
            this.revision = revision;
            this.anchorNanos = nowNanos;
            this.fromY = authoritativeY;
            this.toY = authoritativeY;
            this.moving = false;
            this.remainingTicks = 0.0D;

            if (!moving) {
                if (Double.isFinite(targetY)) {
                    // Completion, stop and reset publish their exact new resting height.
                    this.toY = targetY;
                }
            } else if (isUsablePlan(planStartY, targetY, totalTicks, authoritativeY)) {
                double plannedDistance = targetY - planStartY;
                if (plannedDistance == 0.0D) {
                    this.toY = targetY;
                } else {
                    // A player can first see this revision halfway through a move.
                    // Start exactly where the entity is, over the time it has left.
                    double progress = (authoritativeY - planStartY) / plannedDistance;
                    progress = Math.max(0.0D, Math.min(1.0D, progress));
                    if (progress < 1.0D) {
                        // Keep the fractional remainder. Quantizing this to an int can turn
                        // sub-tick codec noise into a whole tick of endpoint drift or snap.
                        this.remainingTicks = totalTicks * (1.0D - progress);
                        this.toY = targetY;
                        this.moving = true;
                    } else {
                        this.toY = targetY;
                    }
                }
            }
        }

        if (!this.moving) {
            return this.toY;
        }
        double elapsedTicks = (nowNanos - this.anchorNanos) / NANOS_PER_TICK;
        return FlagMotion.sampleY(this.fromY, this.toY, this.remainingTicks, elapsedTicks);
    }

    private static boolean isUsablePlan(double planStartY, double targetY, int totalTicks, double authoritativeY) {
        if (totalTicks <= 0 || !Double.isFinite(planStartY) || !Double.isFinite(targetY)
                || !Double.isFinite(authoritativeY)) {
            return false;
        }
        double plannedDistance = targetY - planStartY;
        return Double.isFinite(plannedDistance);
    }
}

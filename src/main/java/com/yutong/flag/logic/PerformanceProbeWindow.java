package com.yutong.flag.logic;

/**
 * Small single-thread sampling window used by the opt-in diagnostics. It only
 * aggregates counters and nanoseconds; it never samples stack traces or creates
 * threads and is not a substitute for a JVM profiler.
 */
public final class PerformanceProbeWindow {
    public static final long DEFAULT_INTERVAL_NANOS = 5_000_000_000L;
    public static final long SLOW_FRAME_NANOS = 33_000_000L;
    public static final long VERY_SLOW_FRAME_NANOS = 50_000_000L;
    public static final long SEVERE_FRAME_NANOS = 100_000_000L;

    private final long intervalNanos;
    private final long slowThresholdNanos;
    private final long verySlowThresholdNanos;
    private final long severeThresholdNanos;
    private boolean started;
    private long windowStartNanos;
    private long lastSampleNanos;
    private long samples;
    private long sampleTotalNanos;
    private long maxSampleNanos;
    private long slowSamples;
    private long verySlowSamples;
    private long severeSamples;
    private long workSamples;
    private long workTotalNanos;
    private long maxWorkNanos;

    public PerformanceProbeWindow() {
        this(DEFAULT_INTERVAL_NANOS);
    }

    public PerformanceProbeWindow(long intervalNanos) {
        this(intervalNanos, SLOW_FRAME_NANOS, VERY_SLOW_FRAME_NANOS, SEVERE_FRAME_NANOS);
    }

    /**
     * @param slowThresholdNanos first threshold for an unusually long interval.
     *        Render frames use the default 33/50/100 ms; server ticks have a
     *        different 50 ms baseline and supply their own thresholds.
     */
    public PerformanceProbeWindow(long intervalNanos, long slowThresholdNanos,
                                  long verySlowThresholdNanos, long severeThresholdNanos) {
        if (intervalNanos <= 0L) { throw new IllegalArgumentException("interval must be positive"); }
        if (slowThresholdNanos < 0L || verySlowThresholdNanos < slowThresholdNanos
                || severeThresholdNanos < verySlowThresholdNanos) {
            throw new IllegalArgumentException("thresholds must be non-negative and non-decreasing");
        }
        this.intervalNanos = intervalNanos;
        this.slowThresholdNanos = slowThresholdNanos;
        this.verySlowThresholdNanos = verySlowThresholdNanos;
        this.severeThresholdNanos = severeThresholdNanos;
    }

    /**
     * Records the timestamp of a completed frame or the start of a server tick.
     * The first timestamp opens the window; the following differences are the
     * observed frame intervals / tick-spacing.
     */
    public void recordSample(long nowNanos) {
        if (!this.started || nowNanos < this.lastSampleNanos) {
            start(nowNanos);
            return;
        }
        long elapsed = nowNanos - this.lastSampleNanos;
        this.lastSampleNanos = nowNanos;
        this.samples++;
        this.sampleTotalNanos += elapsed;
        if (elapsed > this.maxSampleNanos) { this.maxSampleNanos = elapsed; }
        if (elapsed >= this.slowThresholdNanos) { this.slowSamples++; }
        if (elapsed >= this.verySlowThresholdNanos) { this.verySlowSamples++; }
        if (elapsed >= this.severeThresholdNanos) { this.severeSamples++; }
    }

    /** Adds one duration spent in a marked piece of work. Negative or non-finite values are ignored. */
    public void recordWork(long durationNanos) {
        if (durationNanos < 0L) { return; }
        this.workSamples++;
        this.workTotalNanos += durationNanos;
        if (durationNanos > this.maxWorkNanos) { this.maxWorkNanos = durationNanos; }
    }

    /** True once the configured reporting interval has elapsed since this window opened. */
    public boolean isDue(long nowNanos) {
        return this.started && nowNanos >= this.windowStartNanos
                && nowNanos - this.windowStartNanos >= this.intervalNanos;
    }

    /** Close a reported window. The supplied timestamp is the first boundary of the next one. */
    public void roll(long nowNanos) {
        start(nowNanos);
    }

    /** Drop an incomplete window, for example when diagnostics are switched off or a session ends. */
    public void discard() {
        this.started = false;
        clearCounters();
        this.windowStartNanos = 0L;
        this.lastSampleNanos = 0L;
    }

    private void start(long nowNanos) {
        clearCounters();
        this.started = true;
        this.windowStartNanos = nowNanos;
        this.lastSampleNanos = nowNanos;
    }

    private void clearCounters() {
        this.samples = 0L;
        this.sampleTotalNanos = 0L;
        this.maxSampleNanos = 0L;
        this.slowSamples = 0L;
        this.verySlowSamples = 0L;
        this.severeSamples = 0L;
        this.workSamples = 0L;
        this.workTotalNanos = 0L;
        this.maxWorkNanos = 0L;
    }

    public boolean isStarted() { return this.started; }
    public long windowStartNanos() { return this.windowStartNanos; }
    public long samples() { return this.samples; }
    public long sampleTotalNanos() { return this.sampleTotalNanos; }
    public long maxSampleNanos() { return this.maxSampleNanos; }
    public long slowSamples() { return this.slowSamples; }
    public long verySlowSamples() { return this.verySlowSamples; }
    public long severeSamples() { return this.severeSamples; }
    public long workSamples() { return this.workSamples; }
    public long workTotalNanos() { return this.workTotalNanos; }
    public long maxWorkNanos() { return this.maxWorkNanos; }

    public double averageSampleNanos() {
        return this.samples == 0L ? 0.0D : (double) this.sampleTotalNanos / this.samples;
    }

    public double averageWorkNanos() {
        return this.workSamples == 0L ? 0.0D : (double) this.workTotalNanos / this.workSamples;
    }
}

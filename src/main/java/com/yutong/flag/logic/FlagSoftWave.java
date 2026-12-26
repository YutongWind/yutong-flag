package com.yutong.flag.logic;

/**
 * Client-side, time-based soft-wave geometry for the flat flag surface.
 *
 * <p>The origin is the top of the mast axis. The hoist edge AB lies at local
 * x=0 and is completely fixed for every height and time. The cloth extends
 * toward +X; wave amplitude grows toward the right-hand free edge CD and the
 * phase travels in the same AB -> CD direction. The model is born in the
 * mast-local frame, so rotating the rendered pose rotates the complete wave
 * without changing its sampling or the authoritative entity.</p>
 *
 * <p>Coordinates returned are mast-local: +X right/fly, +Y up, +Z front.
 * The normal is the normalized cross product of the actual deformed surface
 * tangents, including the small in-plane sway and lift.</p>
 */
public final class FlagSoftWave {
    public static final int COLUMNS = 32;
    public static final int ROWS = 24;
    /** floats per sampled vertex: x, y, z, normal x/y/z, brightness. */
    public static final int STRIDE = 7;
    public static final double PERIOD_SECONDS = 3.8D;
    /** Maximum local depth before the existing user scale is applied. */
    public static final double AMPLITUDE = 0.12D;
    public static final double MIN_SHADE = 0.72D;
    public static final double MAX_SWAY = 0.04D;
    public static final double MAX_LIFT = 0.055D;
    public static final double DEFAULT_WAVE_AMPLITUDE = 1.0D;
    public static final double MAX_WAVE_AMPLITUDE = 4.0D;

    private static final double TAU = Math.PI * 2.0D;
    private static final double WAVELENGTH = 2.4D;
    private static final double MIN_CYCLES = 0.6D;
    private static final double MAX_CYCLES = 3.0D;
    private static final double GROWTH = 1.45D;
    private static final double Y_BEND = 1.15D;
    private static final double SECOND_HARMONIC = 0.14D;
    private static final double SECOND_Y_BEND = 0.8D;
    private static final double SECOND_PHASE = 0.6D;
    // Gentle ripple of the free cloth in its own plane; both vanish at the hoist.
    private static final double LIFT = MAX_LIFT;
    private static final double LIFT_LAG = 0.55D;
    private static final double SWAY = MAX_SWAY;
    private static final double SWAY_LAG = 0.9D;
    // Directional shading relative to a flat, fully lit surface with normal +Z.
    private static final double LIGHT_X = 0.62D;
    private static final double LIGHT_Y = 0.38D;

    public record Sample(double x, double y, double z,
                         double normalX, double normalY, double normalZ, double shade) {
    }

    private FlagSoftWave() {
    }

    public static int vertexCount() {
        return (COLUMNS + 1) * (ROWS + 1);
    }

    /** Supported sampling tiers: full (1), half (2), quarter (4) and eighth (8). */
    public static int gridStep(int requestedStep) {
        return requestedStep == 8 ? 8 : requestedStep == 4 ? 4 : requestedStep == 2 ? 2 : 1;
    }

    public static int sampledColumns(int step) {
        return COLUMNS / gridStep(step) + 1;
    }

    public static int sampledRows(int step) {
        return ROWS / gridStep(step) + 1;
    }

    public static int vertexCount(int step) {
        return sampledColumns(step) * sampledRows(step);
    }

    /**
     * Samples one surface point. {@code u} runs from the fixed mast-side hoist
     * (0) to the free fly edge (1); {@code s} runs from the attached top (0)
     * to the lower edge (1). At u=0, (x,y,z)=(0,-s*height,0) for all inputs.
     */
    public static Sample sample(double u, double s, double width, double height, double timeSeconds) {
        return sample(u, s, width, height, timeSeconds, DEFAULT_WAVE_AMPLITUDE);
    }

    /** As above, with {@code waveAmplitude} multiplying every cloth displacement (0 = flat, 1 = default). */
    public static Sample sample(double u, double s, double width, double height, double timeSeconds, double waveAmplitude) {
        float[] one = new float[STRIDE];
        double safeWidth = safeWidth(width);
        evaluate(clamp01(u), clamp01(s), safeWidth, safeHeight(height), safeTime(timeSeconds), safeAmplitude(waveAmplitude), one, 0);
        return new Sample(one[0], one[1], one[2], one[3], one[4], one[5], one[6]);
    }

    /** Fills a reusable row-major grid, row 0 at the top and column 0 at the hoist. */
    public static void fillGrid(double width, double height, double timeSeconds, float[] out) {
        fillGrid(width, height, timeSeconds, DEFAULT_WAVE_AMPLITUDE, out);
    }

    public static void fillGrid(double width, double height, double timeSeconds, double waveAmplitude, float[] out) {
        fillGrid(width, height, timeSeconds, waveAmplitude, 1, out);
    }

    /**
     * Fills a compact reusable grid for a sampling tier. Step 2 keeps every second
     * row/column, step 4 every fourth and step 8 every eighth; each retained vertex
     * is evaluated by the same wave function as the full grid, so LOD only changes
     * tessellation.
     */
    public static void fillGrid(double width, double height, double timeSeconds, double waveAmplitude,
                                int lodStep, float[] out) {
        int step = gridStep(lodStep);
        int required = vertexCount(step) * STRIDE;
        if (out == null || out.length < required) {
            throw new IllegalArgumentException("Soft-wave output needs " + required + " floats");
        }
        double safeWidth = safeWidth(width);
        double safeHeight = safeHeight(height);
        double time = safeTime(timeSeconds);
        double amplitude = safeAmplitude(waveAmplitude);
        int offset = 0;
        for (int row = 0; row <= ROWS; row += step) {
            double s = row / (double) ROWS;
            for (int col = 0; col <= COLUMNS; col += step) {
                evaluate(col / (double) COLUMNS, s, safeWidth, safeHeight, time, amplitude, out, offset);
                offset += STRIDE;
            }
        }
    }

    private static void evaluate(double u, double s, double width, double height, double time, double strength,
                                 float[] out, int offset) {
        double restX = u * width;
        double cycles = clamp(width / WAVELENGTH, MIN_CYCLES, MAX_CYCLES);
        double phaseU = TAU * cycles;
        double phaseRateX = phaseU / width;
        double omega = TAU / PERIOD_SECONDS;
        // A minus-omega*t phase is a wave travelling toward +X, from hoist to fly.
        double phase = phaseRateX * restX + Y_BEND * s - omega * time;
        double swayPhase = phase + SWAY_LAG;
        double liftPhase = phase + LIFT_LAG;
        double second = 2.0D * phase + SECOND_Y_BEND * s + SECOND_PHASE;
        double primarySin = Math.sin(phase);
        double primaryCos = Math.cos(phase);
        double secondSin = Math.sin(second);
        double secondCos = Math.cos(second);
        double swaySin = Math.sin(swayPhase);
        double swayCos = Math.cos(swayPhase);
        double liftSin = Math.sin(liftPhase);
        double liftCos = Math.cos(liftPhase);

        // Power growth fixes both displacement and slope at the mast-side hoist.
        double envelope = Math.pow(u, GROWTH);
        // d(u^p)/du is zero at the hoist and must not evaluate 0^-0.55 there.
        double envelopeRate = u <= 0.0D ? 0.0D : GROWTH * Math.pow(u, GROWTH - 1.0D);
        double normalization = AMPLITUDE / (1.0D + SECOND_HARMONIC);
        double wave = primarySin + SECOND_HARMONIC * secondSin;
        // A narrow flag needs proportionally less sideways motion: otherwise
        // the ripple would be wider than the cloth and fold it back over the mast.
        double swayAmplitude = strength * SWAY * Math.min(1.0D, width / 0.5D);
        double liftAmplitude = strength * LIFT;
        double depthAmplitude = strength * normalization;

        double x = restX + swayAmplitude * envelope * swaySin;
        double y = -s * height + liftAmplitude * envelope * liftCos;
        double z = depthAmplitude * envelope * wave;

        // Tangents of the parametric surface P(u,s) = (x,y,z).
        double xU = width + swayAmplitude * (envelopeRate * swaySin + envelope * swayCos * phaseU);
        double xS = swayAmplitude * envelope * swayCos * Y_BEND;
        double yU = liftAmplitude * (envelopeRate * liftCos - envelope * liftSin * phaseU);
        double yS = -height - liftAmplitude * envelope * liftSin * Y_BEND;
        double zU = depthAmplitude * (envelopeRate * wave
                + envelope * (primaryCos * phaseU + SECOND_HARMONIC * secondCos * 2.0D * phaseU));
        double zS = depthAmplitude * envelope * (primaryCos * Y_BEND
                + SECOND_HARMONIC * secondCos * (2.0D * Y_BEND + SECOND_Y_BEND));

        // P_s x P_u gives +Z on the flat cloth and follows folds and in-plane bends.
        double nx = yS * zU - zS * yU;
        double ny = zS * xU - xS * zU;
        double nz = xS * yU - yS * xU;
        double inverseLength = 1.0D / Math.sqrt(nx * nx + ny * ny + nz * nz);
        nx *= inverseLength;
        ny *= inverseLength;
        nz *= inverseLength;

        // Modulate the original RGBA only subtly. A flat surface stays fully bright.
        double lit = nx * LIGHT_X + ny * LIGHT_Y + nz;
        double shade = clamp(lit, MIN_SHADE, 1.0D);

        out[offset] = (float) x;
        out[offset + 1] = (float) y;
        out[offset + 2] = (float) z;
        out[offset + 3] = (float) nx;
        out[offset + 4] = (float) ny;
        out[offset + 5] = (float) nz;
        out[offset + 6] = (float) shade;
    }

    private static double safeWidth(double width) {
        return Double.isFinite(width) && width > 0.0D ? width : 1.0D;
    }

    private static double safeHeight(double height) {
        return Double.isFinite(height) && height > 0.0D ? height : 1.5D;
    }

    private static double safeTime(double timeSeconds) {
        if (!Double.isFinite(timeSeconds)) {
            return 0.0D;
        }
        double wrapped = timeSeconds % PERIOD_SECONDS;
        return wrapped < 0.0D ? wrapped + PERIOD_SECONDS : wrapped;
    }

    /** Non-finite input falls back to the original wave; finite values are bounded to 0..4. */
    public static double safeAmplitude(double waveAmplitude) {
        return Double.isFinite(waveAmplitude) ? clamp(waveAmplitude, 0.0D, MAX_WAVE_AMPLITUDE) : DEFAULT_WAVE_AMPLITUDE;
    }

    private static double clamp01(double value) {
        return Double.isFinite(value) ? clamp(value, 0.0D, 1.0D) : 0.0D;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}

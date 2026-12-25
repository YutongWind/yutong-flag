package com.yutong.flag.logic;

/**
 * Client-side, time-based soft-wave geometry for the flat flag surface.
 *
 * <p>The cloth is only a visual deformation of a flat image: the hoist edge (top)
 * stays fixed, while a regular travelling wave bends the surface out of its XY
 * plane with growing amplitude toward the free bottom edge. Small in-plane
 * sway and lift let the lower cloth ripple visibly even when viewed head-on.
 * A small second harmonic rounds the waveform without turning it into random
 * flutter. Nothing here moves the authoritative entity or changes collision.</p>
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
    private static final double LIFT = 0.055D;
    private static final double LIFT_LAG = 0.55D;
    private static final double SWAY = 0.04D;
    private static final double SWAY_LAG = 0.9D;
    // Directional shading expressed relative to a flat, fully lit surface.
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

    /**
     * Samples one surface point. {@code u} runs left (0) to right (1); {@code s}
     * runs from the fixed top edge (0) to the free bottom edge (1).
     */
    public static Sample sample(double u, double s, double width, double height, double timeSeconds) {
        float[] one = new float[STRIDE];
        double safeWidth = safeWidth(width);
        evaluate(clamp01(u), clamp01(s), safeWidth, safeHeight(height), safeTime(timeSeconds), one, 0);
        return new Sample(one[0], one[1], one[2], one[3], one[4], one[5], one[6]);
    }

    /**
     * Fills a reusable array with a row-major grid, row 0 at the top edge. The
     * renderer writes these vertices every frame without per-vertex allocation.
     */
    public static void fillGrid(double width, double height, double timeSeconds, float[] out) {
        int required = vertexCount() * STRIDE;
        if (out == null || out.length < required) {
            throw new IllegalArgumentException("Soft-wave output needs " + required + " floats");
        }
        double safeWidth = safeWidth(width);
        double safeHeight = safeHeight(height);
        double time = safeTime(timeSeconds);
        int offset = 0;
        for (int row = 0; row <= ROWS; row++) {
            double s = row / (double) ROWS;
            for (int col = 0; col <= COLUMNS; col++) {
                evaluate(col / (double) COLUMNS, s, safeWidth, safeHeight, time, out, offset);
                offset += STRIDE;
            }
        }
    }

    private static void evaluate(double u, double s, double width, double height, double time,
                                 float[] out, int offset) {
        double x = (u - 0.5D) * width;
        double y = height * (0.5D - s);

        // Keep the wavelength in a comfortable range for tiny symbols and very
        // wide banners alike; the wave therefore never becomes visual noise.
        double cycles = clamp(width / WAVELENGTH, MIN_CYCLES, MAX_CYCLES);
        double k = TAU * cycles / width;
        double omega = TAU / PERIOD_SECONDS;
        double phase = k * x + Y_BEND * s - omega * time;
        double second = 2.0D * phase + SECOND_Y_BEND * s + SECOND_PHASE;
        double primarySin = Math.sin(phase);
        double primaryCos = Math.cos(phase);
        double secondSin = Math.sin(second);
        double secondCos = Math.cos(second);

        // Power growth keeps both displacement and slope zero at the fastening
        // line, then lets the lower free cloth move more than the upper cloth.
        double envelope = Math.pow(s, GROWTH);
        double envelopeSlope = GROWTH * Math.pow(s, GROWTH - 1.0D);
        double wave = primarySin + SECOND_HARMONIC * secondSin;
        double normalization = AMPLITUDE / (1.0D + SECOND_HARMONIC);
        double z = normalization * envelope * wave;

        double dzDx = normalization * envelope * k
                * (primaryCos + SECOND_HARMONIC * 2.0D * secondCos);
        double dzDs = normalization * (envelopeSlope * wave
                + envelope * (primaryCos * Y_BEND
                + SECOND_HARMONIC * secondCos * (2.0D * Y_BEND + SECOND_Y_BEND)));
        // y decreases as s increases, hence the minus sign for dz/dy.
        double dzDy = -dzDs / height;

        // Keep the depth fold as the main motion, but also let the free part
        // breathe sideways and rise/fall a little. This produces a moving soft
        // silhouette straight-on instead of shading-only motion on a rectangle.
        x += SWAY * envelope * Math.sin(phase + SWAY_LAG);
        y += LIFT * envelope * Math.cos(phase + LIFT_LAG);

        double nx = -dzDx;
        double ny = -dzDy;
        double inverseLength = 1.0D / Math.sqrt(nx * nx + ny * ny + 1.0D);
        nx *= inverseLength;
        ny *= inverseLength;
        double nz = inverseLength;

        // The texture keeps its original RGBA; folds only modulate brightness.
        // Flat cloth stays exactly as bright as it was before this prototype.
        double lit = (1.0D - dzDx * LIGHT_X - dzDy * LIGHT_Y)
                / Math.sqrt(1.0D + dzDx * dzDx + dzDy * dzDy);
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

    private static double clamp01(double value) {
        return Double.isFinite(value) ? clamp(value, 0.0D, 1.0D) : 0.0D;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}

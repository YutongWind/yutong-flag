package com.yutong.flag.logic;

/**
 * Uniform-scale free transform. Offsets are world blocks; rotations pivot on
 * the mast's vertical axis at the cloth's top attachment point. Symmetry is a
 * texture-space mirror and never moves the mast-side hoist edge.
 */
public record FlagTransform(float offsetX, float offsetY, float offsetZ, float scale,
                            float yaw, float pitch, float roll, float waveAmplitude, FlagSymmetry symmetry) {
    public static final float DEFAULT_WAVE_AMPLITUDE = 1.0F;
    public static final FlagTransform IDENTITY = new FlagTransform(0, 0, 0, 1, 0, 0, 0,
            DEFAULT_WAVE_AMPLITUDE, FlagSymmetry.NONE);

    public FlagTransform {
        symmetry = symmetry == null ? FlagSymmetry.NONE : symmetry;
    }

    /** Source-compatible constructor for saved transforms that predate symmetry. */
    public FlagTransform(float offsetX, float offsetY, float offsetZ, float scale,
                         float yaw, float pitch, float roll) {
        this(offsetX, offsetY, offsetZ, scale, yaw, pitch, roll, DEFAULT_WAVE_AMPLITUDE, FlagSymmetry.NONE);
    }

    /** r09 source-compatible constructor: omitting the flutter amount keeps the original wave. */
    public FlagTransform(float offsetX, float offsetY, float offsetZ, float scale,
                         float yaw, float pitch, float roll, FlagSymmetry symmetry) {
        this(offsetX, offsetY, offsetZ, scale, yaw, pitch, roll, DEFAULT_WAVE_AMPLITUDE, symmetry);
    }

    public FlagTransform withSymmetry(FlagSymmetry value) {
        return new FlagTransform(offsetX, offsetY, offsetZ, scale, yaw, pitch, roll, waveAmplitude, value);
    }

    public FlagTransform withWaveAmplitude(float value) {
        return new FlagTransform(offsetX, offsetY, offsetZ, scale, yaw, pitch, roll, value, symmetry);
    }

    public static RequestResult validate(float ox, float oy, float oz, float scale, float yaw, float pitch, float roll) {
        return validate(ox, oy, oz, scale, yaw, pitch, roll, DEFAULT_WAVE_AMPLITUDE);
    }

    public static RequestResult validateWaveAmplitude(float amplitude) {
        if (!Float.isFinite(amplitude)) {
            return RequestResult.INVALID_PARAMS;
        }
        double min = com.yutong.flag.config.FlagConfig.minWaveAmplitude();
        double max = com.yutong.flag.config.FlagConfig.maxWaveAmplitude();
        if (min > max || amplitude < min || amplitude > max) {
            return RequestResult.INVALID_PARAMS;
        }
        return RequestResult.OK;
    }

    public static RequestResult validate(float ox, float oy, float oz, float scale, float yaw, float pitch, float roll,
                                         float waveAmplitude) {
        if (!finite(ox) || !finite(oy) || !finite(oz) || !finite(scale) || !finite(yaw) || !finite(pitch) || !finite(roll)) {
            return RequestResult.INVALID_PARAMS;
        }
        double offset = com.yutong.flag.config.FlagConfig.maxOffset();
        if (Math.abs(ox) > offset || Math.abs(oy) > offset || Math.abs(oz) > offset) {
            return RequestResult.INVALID_PARAMS;
        }
        double min = com.yutong.flag.config.FlagConfig.minScale();
        double max = com.yutong.flag.config.FlagConfig.maxScale();
        if (scale < min || scale > max) {
            return RequestResult.INVALID_PARAMS;
        }
        return validateWaveAmplitude(waveAmplitude);
    }

    /** Wrap degrees into [-limit, limit], rejecting non-finite input. */
    public static float normalizeAngle(float degrees, float limit) {
        if (!finite(degrees)) {
            return Float.NaN;
        }
        double period = limit * 2.0;
        double value = ((degrees + limit) % period + period) % period - limit;
        return (float) value;
    }

    private static boolean finite(float value) {
        return Float.isFinite(value);
    }
}

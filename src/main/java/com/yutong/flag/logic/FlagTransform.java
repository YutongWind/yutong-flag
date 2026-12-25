package com.yutong.flag.logic;

/** Uniform-scale free transform. Offsets are world blocks; angles are degrees about the image centre. */
public record FlagTransform(float offsetX, float offsetY, float offsetZ, float scale,
                            float yaw, float pitch, float roll) {
    public static final FlagTransform IDENTITY = new FlagTransform(0, 0, 0, 1, 0, 0, 0);

    public static RequestResult validate(float ox, float oy, float oz, float scale, float yaw, float pitch, float roll) {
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
        return RequestResult.OK;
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

package com.yutong.flag.logic;

/** Distance policy for the distance-independent cloth pass. */
public final class FlagRenderDistance {
    /** Upper bound of the server-synchronised and local render settings. */
    public static final int MAX_RENDER_DISTANCE = 1024;

    private FlagRenderDistance() { }

    /**
     * @param dx camera-to-hoist offset on world X, in blocks
     * @param dy camera-to-hoist offset on world Y, in blocks
     * @param dz camera-to-hoist offset on world Z, in blocks
     * @param maxRenderDistance configured radius in blocks; zero or less disables the pass
     * @return true only for finite offsets inside the inclusive spherical radius
     */
    public static boolean isWithin(double dx, double dy, double dz, int maxRenderDistance) {
        if (maxRenderDistance <= 0 || !Double.isFinite(dx) || !Double.isFinite(dy) || !Double.isFinite(dz)) {
            return false;
        }
        double distanceSquared = dx * dx + dy * dy + dz * dz;
        double limit = maxRenderDistance;
        // Testing the finite sum also rejects overflow from otherwise finite, extreme offsets.
        return Double.isFinite(distanceSquared) && distanceSquared <= limit * limit;
    }
}

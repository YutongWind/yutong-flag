package com.yutong.flag.logic;

/**
 * Chooses the distant-cloth radius for the connected world.
 *
 * <p>A multiplayer server owns the render budget: its configured limit replaces
 * the player's local fallback as soon as the login/reload settings packet arrives.
 * Clearing the session drops that authority again.</p>
 */
public final class FlagRenderPolicy {
    private Integer serverLimit;

    /** @return true when a valid server value was accepted (including an unchanged refresh). */
    public boolean acceptServerLimit(int maxRenderDistance) {
        if (!isValidLimit(maxRenderDistance)) { return false; }
        this.serverLimit = maxRenderDistance;
        return true;
    }

    public void clearServerLimit() { this.serverLimit = null; }

    public boolean hasServerLimit() { return this.serverLimit != null; }

    /** The server limit wins when present; the bounded local value is only an offline fallback. */
    public int effectiveDistance(int localFallback) {
        if (this.serverLimit != null) { return this.serverLimit; }
        return Math.max(0, Math.min(FlagRenderDistance.MAX_RENDER_DISTANCE, localFallback));
    }

    public static boolean isValidLimit(int distance) {
        return distance >= 0 && distance <= FlagRenderDistance.MAX_RENDER_DISTANCE;
    }
}

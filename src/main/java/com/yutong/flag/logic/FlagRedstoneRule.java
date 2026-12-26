package com.yutong.flag.logic;

import com.yutong.flag.config.FlagConfig;

/** Per-core edge rule. Power is sampled from the core's own six neighbours; it is never stored as state here. */
public record FlagRedstoneRule(Edge rising, Edge falling) {
    public static final FlagRedstoneRule NONE = new FlagRedstoneRule(Edge.NONE, Edge.NONE);

    public FlagRedstoneRule {
        rising = rising == null ? Edge.NONE : rising;
        falling = falling == null ? Edge.NONE : falling;
    }

    /**
     * Only a crossing of zero is an edge. Power changes between two nonzero
     * levels (for example 15 -> 7 -> 13) and a steady signal never retrigger.
     */
    public FlagRedstoneAction triggeredAction(int previousPower, int currentPower) {
        if (previousPower == 0 && currentPower > 0) { return this.rising.action(); }
        if (currentPower == 0 && previousPower > 0) { return this.falling.action(); }
        return FlagRedstoneAction.NONE;
    }

    public Edge triggeredEdge(int previousPower, int currentPower) {
        if (previousPower == 0 && currentPower > 0) { return this.rising; }
        if (currentPower == 0 && previousPower > 0) { return this.falling; }
        return Edge.NONE;
    }

    public record Edge(FlagRedstoneAction action, double distance, double duration) {
        public static final Edge NONE = new Edge(FlagRedstoneAction.NONE, 0.0D, 0.0D);
        public Edge {
            action = action == null ? FlagRedstoneAction.NONE : action;
            if (!action.needsPlan()) { distance = 0.0D; duration = 0.0D; }
        }
    }

    /** Check one edge as it would be used in the given direction. */
    public static RequestResult validate(Edge edge) {
        if (edge == null || edge.action() == null) { return RequestResult.INVALID_PARAMS; }
        if (!edge.action().needsPlan()) { return RequestResult.OK; }
        return FlagMotion.planMove(edge.action() == FlagRedstoneAction.MOVE_UP, 0.0D, edge.distance(), edge.duration(),
                FlagConfig.maxMoveDistance(), FlagConfig.minMoveTime(), FlagConfig.maxMoveTime())
                .isPresent() ? RequestResult.OK : RequestResult.INVALID_PARAMS;
    }
}

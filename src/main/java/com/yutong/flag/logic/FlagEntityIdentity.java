package com.yutong.flag.logic;

/**
 * Pure ownership rule shared by every cloth pass. Entity ids are unique within
 * a client level; choosing the smallest id makes one loaded copy the sole owner
 * even when older saves contain several entities bound to the same core.
 */
public final class FlagEntityIdentity {
    private FlagEntityIdentity() { }

    public static int canonicalId(int candidateId, Iterable<Integer> aliveIds) {
        int best = candidateId;
        if (aliveIds != null) {
            for (Integer id : aliveIds) {
                if (id != null && id < best) { best = id; }
            }
        }
        return best;
    }

    public static boolean isCanonical(int candidateId, Iterable<Integer> aliveIds) {
        return candidateId == canonicalId(candidateId, aliveIds);
    }
}

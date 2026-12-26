package com.yutong.flag.logic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Session-local world view cache. The server's directory remains the authority. */
public final class FlagViewStore {
    private final Map<UUID, FlagViewState> states = new LinkedHashMap<>();

    /** @return true only when the authoritative state was added or changed. */
    public boolean upsert(FlagViewState state) {
        if (!FlagViewState.isValid(state)) { return false; }
        FlagViewState previous = this.states.put(state.flagId(), state);
        return !state.equals(previous);
    }

    public boolean remove(UUID flagId) {
        return flagId != null && this.states.remove(flagId) != null;
    }

    public void clear() { this.states.clear(); }

    public FlagViewState find(UUID flagId) { return flagId == null ? null : this.states.get(flagId); }

    public List<FlagViewState> forDimension(String dimension) {
        List<FlagViewState> result = new ArrayList<>();
        for (FlagViewState state : this.states.values()) {
            if (state.dimension().equals(dimension)) { result.add(state); }
        }
        return List.copyOf(result);
    }

    public int size() { return this.states.size(); }
}

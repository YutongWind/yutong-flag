package com.yutong.flag.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Pure name index shared by the world registry and its unit tests.
 *
 * <p>Names are unique without regard to case. The UUID is the identity: a rename
 * keeps it, a failed rename changes nothing, and removal releases the name.
 * Automatic flag_N allocation is monotonic and never recycles a retired number.</p>
 */
public final class FlagNameTable {
    public static final int MAX_LENGTH = 32;
    private final Map<String, UUID> idByKey = new LinkedHashMap<>();
    private final Map<UUID, String> nameById = new LinkedHashMap<>();
    private int nextNumber = 1;

    public void setNextNumber(int value) {
        this.nextNumber = Math.max(1, value);
    }

    public int nextNumber() {
        return this.nextNumber;
    }

    /** Restore one persisted binding. Invalid, duplicate-id and duplicate-name rows are rejected without changes. */
    public boolean restore(UUID id, String name) {
        if (id == null || this.nameById.containsKey(id) || !validName(name)) {
            return false;
        }
        String key = key(name);
        if (this.idByKey.containsKey(key)) {
            return false;
        }
        this.nameById.put(id, name);
        this.idByKey.put(key, id);
        return true;
    }

    /** Allocate the next unused automatic name for a brand-new identity. */
    public String allocate(UUID id) {
        if (id == null || this.nameById.containsKey(id)) {
            throw new IllegalArgumentException("Automatic names require a new, non-null identity");
        }
        int candidate = this.nextNumber;
        String name = "flag_" + candidate;
        while (this.idByKey.containsKey(key(name))) {
            if (candidate == Integer.MAX_VALUE) {
                throw new IllegalStateException("Automatic flag names are exhausted");
            }
            candidate++;
            name = "flag_" + candidate;
        }
        // Never wrap to 1: retired numbers stay retired even at the integer limit.
        this.nextNumber = candidate == Integer.MAX_VALUE ? candidate : candidate + 1;
        this.nameById.put(id, name);
        this.idByKey.put(key(name), id);
        return name;
    }

    public RequestResult rename(UUID id, String newName) {
        if (!validName(newName)) {
            return RequestResult.INVALID_PARAMS;
        }
        String oldName = id == null ? null : this.nameById.get(id);
        if (oldName == null) {
            return RequestResult.UNKNOWN_FLAG;
        }
        String newKey = key(newName);
        UUID owner = this.idByKey.get(newKey);
        if (owner != null && !owner.equals(id)) {
            return RequestResult.NAME_TAKEN;
        }
        this.idByKey.remove(key(oldName), id);
        this.nameById.put(id, newName);
        this.idByKey.put(newKey, id);
        return RequestResult.OK;
    }

    /** Release the binding owned by this id. Returns the old name, or null if the id was not registered. */
    public String remove(UUID id) {
        String oldName = id == null ? null : this.nameById.remove(id);
        if (oldName != null) {
            this.idByKey.remove(key(oldName), id);
        }
        return oldName;
    }

    public UUID findId(String name) {
        return name == null ? null : this.idByKey.get(key(name));
    }

    public int size() {
        return this.nameById.size();
    }

    public List<String> names() {
        List<String> names = new ArrayList<>(this.nameById.values());
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public static boolean validName(String name) {
        return name != null && !name.isEmpty() && name.length() <= MAX_LENGTH
                && !name.equalsIgnoreCase("up") && !name.equalsIgnoreCase("down")
                && name.matches("[\\p{L}\\p{N}_-]+");
    }

    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}

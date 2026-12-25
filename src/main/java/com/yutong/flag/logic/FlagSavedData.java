package com.yutong.flag.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** World-scoped, authoritative registry of named flagpole systems. */
public final class FlagSavedData extends SavedData {
    private final Map<UUID, FlagRecord> byId = new LinkedHashMap<>();
    private final Map<String, UUID> byName = new LinkedHashMap<>();
    private int nextNumber = 1;

    public static FlagSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FlagSavedData::load, FlagSavedData::new, "yutong_flag_systems");
    }

    public static FlagSavedData load(CompoundTag tag) {
        FlagSavedData data = new FlagSavedData();
        data.nextNumber = Math.max(1, tag.getInt("nextNumber"));
        ListTag list = tag.getList("systems", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            FlagRecord record = FlagRecord.load(list.getCompound(i));
            if (!record.name().isEmpty() && !data.byName.containsKey(key(record.name()))) {
                data.byId.put(record.id(), record);
                data.byName.put(key(record.name()), record.id());
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("nextNumber", this.nextNumber);
        ListTag list = new ListTag();
        for (FlagRecord record : this.byId.values()) {
            list.add(record.save());
        }
        tag.put("systems", list);
        return tag;
    }

    public FlagRecord findAt(ResourceKey<Level> dimension, BlockPos pole) {
        for (FlagRecord record : this.byId.values()) {
            if (record.dimension().equals(dimension) && record.pole().equals(pole)) {
                return record;
            }
        }
        return null;
    }

    public FlagRecord findByName(String name) {
        UUID id = this.byName.get(key(name));
        return id == null ? null : this.byId.get(id);
    }

    public List<FlagRecord> records() {
        return new ArrayList<>(this.byId.values());
    }

    public List<String> names() {
        List<String> names = new ArrayList<>();
        for (FlagRecord record : this.byId.values()) {
            names.add(record.name());
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public FlagRecord create(ResourceKey<Level> dimension, BlockPos pole) {
        String name;
        do {
            name = "flag_" + this.nextNumber++;
        } while (this.byName.containsKey(key(name)));
        FlagRecord record = new FlagRecord(UUID.randomUUID(), name, dimension, pole);
        this.byId.put(record.id(), record);
        this.byName.put(key(record.name()), record.id());
        this.setDirty();
        return record;
    }

    public RequestResult rename(FlagRecord record, String newName) {
        if (!validName(newName)) {
            return RequestResult.INVALID_PARAMS;
        }
        UUID owner = this.byName.get(key(newName));
        if (owner != null && !owner.equals(record.id())) {
            return RequestResult.NAME_TAKEN;
        }
        this.byName.remove(key(record.name()));
        record.rename(newName);
        this.byName.put(key(newName), record.id());
        this.setDirty();
        return RequestResult.OK;
    }

    public FlagRecord removeAt(ResourceKey<Level> dimension, BlockPos pole) {
        FlagRecord record = this.findAt(dimension, pole);
        if (record != null) {
            this.byId.remove(record.id());
            this.byName.remove(key(record.name()));
            this.setDirty();
        }
        return record;
    }

    public void removeAll(List<FlagRecord> records) {
        boolean changed = false;
        for (FlagRecord record : records) {
            if (this.byId.remove(record.id(), record)) {
                this.byName.remove(key(record.name()), record.id());
                changed = true;
            }
        }
        if (changed) { this.setDirty(); }
    }

    public static boolean validName(String name) {
        return name != null && !name.isEmpty() && name.length() <= 32
                && !name.equalsIgnoreCase("up") && !name.equalsIgnoreCase("down")
                && name.matches("[\\p{L}\\p{N}_-]+");
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}

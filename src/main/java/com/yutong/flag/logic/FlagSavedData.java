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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Legacy (r11 and earlier) world-scoped records. Read once by migration, then retained empty as a tombstone. */
public final class FlagSavedData extends SavedData {
    private static final Logger LOGGER = LoggerFactory.getLogger("yutong_flag");
    private final Map<UUID, FlagRecord> byId = new LinkedHashMap<>();
    private final FlagNameTable names = new FlagNameTable();
    private boolean migrated;

    public static FlagSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FlagSavedData::load, FlagSavedData::new, "yutong_flag_systems");
    }

    public static FlagSavedData load(CompoundTag tag) {
        FlagSavedData data = new FlagSavedData();
        data.migrated = tag.getBoolean("migrated_r12");
        data.names.setNextNumber(tag.getInt("nextNumber"));
        ListTag list = tag.getList("systems", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("id")) { continue; }
            try {
                FlagRecord record = FlagRecord.load(entry);
                if (data.byId.containsKey(record.id())) {
                    LOGGER.warn("Ignored duplicate flag system id at saved index {}", i);
                    continue;
                }
                if (data.findAt(record.dimension(), record.pole()) != null) {
                    LOGGER.warn("Ignored flag system {} sharing a binding position with an earlier record", record.id());
                    continue;
                }
                if (!data.names.restore(record.id(), record.name())) {
                    LOGGER.warn("Ignored flag system {} with an invalid or duplicate name", record.id());
                    continue;
                }
                data.byId.put(record.id(), record);
            } catch (RuntimeException ex) {
                LOGGER.warn("Ignored damaged flag system at saved index {}", i, ex);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (this.migrated) {
            tag.putBoolean("migrated_r12", true);
            tag.putInt("nextNumber", this.names.nextNumber());
            return tag;
        }
        tag.putInt("nextNumber", this.names.nextNumber());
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
        UUID id = this.names.findId(name);
        return id == null ? null : this.byId.get(id);
    }

    public List<FlagRecord> records() {
        return new ArrayList<>(this.byId.values());
    }

    public List<String> names() {
        return this.names.names();
    }

    public FlagRecord create(ResourceKey<Level> dimension, BlockPos pole) {
        UUID id = UUID.randomUUID();
        String name = this.names.allocate(id);
        FlagRecord record = new FlagRecord(id, name, dimension, pole);
        this.byId.put(record.id(), record);
        this.setDirty();
        return record;
    }

    public RequestResult rename(FlagRecord record, String newName) {
        if (record == null || this.byId.get(record.id()) != record) {
            return RequestResult.UNKNOWN_FLAG;
        }
        RequestResult result = this.names.rename(record.id(), newName);
        if (result != RequestResult.OK) { return result; }
        record.rename(newName);
        this.setDirty();
        return RequestResult.OK;
    }

    public FlagRecord removeAt(ResourceKey<Level> dimension, BlockPos pole) {
        FlagRecord record = this.findAt(dimension, pole);
        if (record != null) {
            this.byId.remove(record.id(), record);
            this.names.remove(record.id());
            this.setDirty();
        }
        return record;
    }

    public void removeAll(List<FlagRecord> records) {
        boolean changed = false;
        for (FlagRecord record : records) {
            if (this.byId.remove(record.id(), record)) {
                this.names.remove(record.id());
                changed = true;
            }
        }
        if (changed) { this.setDirty(); }
    }

    public static boolean validName(String name) {
        return FlagNameTable.validName(name);
    }

    public boolean isMigrated() { return this.migrated; }
    public int nextNumber() { return this.names.nextNumber(); }

    public void markMigrated() {
        this.byId.clear();
        this.names.setNextNumber(1);
        this.migrated = true;
        this.setDirty();
    }
}

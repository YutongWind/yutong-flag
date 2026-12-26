package com.yutong.flag.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lightweight world routing index: identity, name and location only. The flag data lives in each core's block entity. */
public final class FlagDirectorySavedData extends SavedData {
    private static final Logger LOGGER = LoggerFactory.getLogger("yutong_flag");
    public static final String FILE_NAME = "yutong_flag_directory";
    private final Map<UUID, Entry> byId = new LinkedHashMap<>();
    private final FlagNameTable names = new FlagNameTable();

    public record Entry(UUID id, String name, ResourceKey<Level> dimension, BlockPos pole) {
        public Entry withName(String value) { return new Entry(this.id, value, this.dimension, this.pole); }
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("id", this.id);
            tag.putString("name", this.name);
            tag.putString("dimension", this.dimension.location().toString());
            tag.putLong("pole", this.pole.asLong());
            return tag;
        }
    }

    public static FlagDirectorySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FlagDirectorySavedData::load, FlagDirectorySavedData::new, FILE_NAME);
    }

    public static FlagDirectorySavedData load(CompoundTag tag) {
        FlagDirectorySavedData data = new FlagDirectorySavedData();
        data.names.setNextNumber(tag.getInt("nextNumber"));
        ListTag list = tag.getList("locators", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            try {
                CompoundTag entry = list.getCompound(i);
                if (!entry.hasUUID("id") || !entry.contains("dimension", Tag.TAG_STRING)) { continue; }
                ResourceLocation location = ResourceLocation.tryParse(entry.getString("dimension"));
                if (location == null) { continue; }
                Entry locator = new Entry(entry.getUUID("id"), entry.getString("name"), ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, location), BlockPos.of(entry.getLong("pole")));
                if (data.byId.containsKey(locator.id()) || data.findAt(locator.dimension(), locator.pole()) != null) { continue; }
                if (!data.names.restore(locator.id(), locator.name())) { continue; }
                data.byId.put(locator.id(), locator);
            } catch (RuntimeException ex) {
                LOGGER.warn("Ignored damaged flag directory entry {}", i);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("nextNumber", this.names.nextNumber());
        ListTag list = new ListTag();
        for (Entry entry : this.byId.values()) { list.add(entry.save()); }
        tag.put("locators", list);
        return tag;
    }

    public Entry findById(UUID id) { return id == null ? null : this.byId.get(id); }
    public Entry findAt(ResourceKey<Level> dimension, BlockPos pos) {
        for (Entry entry : this.byId.values()) {
            if (entry.dimension().equals(dimension) && entry.pole().equals(pos)) { return entry; }
        }
        return null;
    }
    public Entry findByName(String name) {
        UUID id = this.names.findId(name);
        return id == null ? null : this.byId.get(id);
    }
    public List<Entry> entries() { return new ArrayList<>(this.byId.values()); }
    public List<String> names() { return this.names.names(); }
    public int nextNumber() { return this.names.nextNumber(); }

    /** Allocate a fresh identity at an empty position. Never reuses a destroyed UUID. */
    public Entry create(ResourceKey<Level> dimension, BlockPos pole) {
        UUID id = UUID.randomUUID();
        String name = this.names.allocate(id);
        Entry entry = new Entry(id, name, dimension, pole.immutable());
        this.byId.put(id, entry);
        this.setDirty();
        return entry;
    }

    /** Restore a migrated record without allocating a new name. */
    public boolean restore(FlagRecord record) {
        if (record == null || this.byId.containsKey(record.id()) || this.findAt(record.dimension(), record.pole()) != null) { return false; }
        if (!this.names.restore(record.id(), record.name())) { return false; }
        this.byId.put(record.id(), new Entry(record.id(), record.name(), record.dimension(), record.pole()));
        this.setDirty();
        return true;
    }

    public RequestResult rename(UUID id, String newName) {
        Entry entry = this.byId.get(id);
        if (entry == null) { return RequestResult.UNKNOWN_FLAG; }
        RequestResult result = this.names.rename(id, newName);
        if (result != RequestResult.OK) { return result; }
        this.byId.put(id, entry.withName(newName));
        this.setDirty();
        return RequestResult.OK;
    }

    public void remove(UUID id) {
        if (this.byId.remove(id) != null) {
            this.names.remove(id);
            this.setDirty();
        }
    }

    public void seedNextNumber(int value) {
        if (this.names.nextNumber() <= 1 && value > 1) {
            this.names.setNextNumber(value);
            this.setDirty();
        }
    }
}

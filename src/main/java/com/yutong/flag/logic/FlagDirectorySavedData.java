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

/** World routing index plus a small persisted display cache; the complete flag data still lives in each core. */
public final class FlagDirectorySavedData extends SavedData {
    private static final Logger LOGGER = LoggerFactory.getLogger("yutong_flag");
    public static final String FILE_NAME = "yutong_flag_directory";
    private final Map<UUID, Entry> byId = new LinkedHashMap<>();
    private final FlagNameTable names = new FlagNameTable();

    public record Entry(UUID id, String name, ResourceKey<Level> dimension, BlockPos pole,
                        FlagViewState view) {
        public Entry(UUID id, String name, ResourceKey<Level> dimension, BlockPos pole) {
            this(id, name, dimension, pole, null);
        }
        public Entry withName(String value) { return new Entry(this.id, value, this.dimension, this.pole, this.view); }
        public Entry withView(FlagViewState value) { return new Entry(this.id, this.name, this.dimension, this.pole, value); }
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("id", this.id);
            tag.putString("name", this.name);
            tag.putString("dimension", this.dimension.location().toString());
            tag.putLong("pole", this.pole.asLong());
            if (this.view != null && FlagViewState.isValid(this.view)) { tag.put("renderView", saveView(this.view)); }
            return tag;
        }
    }

    /** Extra render state only; older directories without it are still valid. */
    private static CompoundTag saveView(FlagViewState view) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("flagId", view.flagId());
        tag.putString("dimension", view.dimension());
        tag.putInt("poleX", view.poleX());
        tag.putInt("poleY", view.poleY());
        tag.putInt("poleZ", view.poleZ());
        tag.putString("imageId", view.imageId());
        FlagTransform transform = view.transform();
        tag.putFloat("offsetX", transform.offsetX());
        tag.putFloat("offsetY", transform.offsetY());
        tag.putFloat("offsetZ", transform.offsetZ());
        tag.putFloat("scale", transform.scale());
        tag.putFloat("yaw", transform.yaw());
        tag.putFloat("pitch", transform.pitch());
        tag.putFloat("roll", transform.roll());
        tag.putFloat("waveAmplitude", transform.waveAmplitude());
        tag.putInt("symmetry", transform.symmetry().id());
        tag.putString("facing", view.facing());
        tag.putDouble("anchorY", view.anchorY());
        tag.putDouble("targetY", view.targetY());
        tag.putBoolean("moving", view.moving());
        tag.putInt("remainingTicks", view.remainingTicks());
        return tag;
    }

    private static FlagViewState loadView(CompoundTag locator, UUID id, ResourceKey<Level> dimension) {
        if (!locator.contains("renderView", Tag.TAG_COMPOUND)) { return null; }
        try {
            CompoundTag tag = locator.getCompound("renderView");
            if (!id.equals(tag.getUUID("flagId"))) { return null; }
            FlagTransform transform = new FlagTransform(tag.getFloat("offsetX"), tag.getFloat("offsetY"),
                    tag.getFloat("offsetZ"), tag.getFloat("scale"), tag.getFloat("yaw"), tag.getFloat("pitch"),
                    tag.getFloat("roll"), tag.getFloat("waveAmplitude"), FlagSymmetry.fromId(tag.getInt("symmetry")));
            FlagViewState view = new FlagViewState(id, tag.getString("dimension"), tag.getInt("poleX"),
                    tag.getInt("poleY"), tag.getInt("poleZ"), tag.getString("imageId"), transform,
                    tag.getString("facing"), tag.getDouble("anchorY"), tag.getDouble("targetY"),
                    tag.getBoolean("moving"), tag.getInt("remainingTicks"));
            return dimension.location().toString().equals(view.dimension()) && FlagViewState.isValid(view) ? view : null;
        } catch (RuntimeException ex) {
            LOGGER.warn("Ignored damaged render state for a flag directory entry");
            return null;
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
                UUID id = entry.getUUID("id");
                ResourceKey<Level> dimension = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, location);
                Entry locator = new Entry(id, entry.getString("name"), dimension, BlockPos.of(entry.getLong("pole")),
                        loadView(entry, id, dimension));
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

    /** Persist the latest display plan. Identity, location and dimension must match the directory entry. */
    public boolean updateView(UUID id, FlagViewState view) {
        Entry entry = this.byId.get(id);
        if (entry == null || !FlagViewState.isValid(view) || !id.equals(view.flagId())
                || !entry.dimension().location().toString().equals(view.dimension())
                || view.poleX() != entry.pole().getX() || view.poleY() != entry.pole().getY()
                || view.poleZ() != entry.pole().getZ()) { return false; }
        if (view.equals(entry.view())) { return false; }
        this.byId.put(id, entry.withView(view));
        this.setDirty();
        return true;
    }

    public void seedNextNumber(int value) {
        if (this.names.nextNumber() <= 1 && value > 1) {
            this.names.setNextNumber(value);
            this.setDirty();
        }
    }
}

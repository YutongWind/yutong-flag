package com.yutong.flag.logic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.UUID;

/** Persistent identity and appearance of an activated flagpole. */
public final class FlagRecord {
    private final UUID id;
    private String name;
    private final ResourceKey<Level> dimension;
    private final net.minecraft.core.BlockPos pole;
    private String imageId = "";
    private FlagTransform transform = FlagTransform.IDENTITY;
    /** Direction of the crank and therefore of the flag's native XY plane. */
    private Direction facing = Direction.NORTH;
    /** A fresh or unspecified record follows defaultFlagVisible; an explicit saved state is retained. */
    private boolean visible;

    public FlagRecord(UUID id, String name, ResourceKey<Level> dimension, net.minecraft.core.BlockPos pole) {
        this.id = id;
        this.name = name;
        this.dimension = dimension;
        this.pole = pole.immutable();
    }

    public UUID id() { return this.id; }
    public String name() { return this.name; }
    void rename(String value) { this.name = value; }
    public ResourceKey<Level> dimension() { return this.dimension; }
    public net.minecraft.core.BlockPos pole() { return this.pole; }
    public String imageId() { return this.imageId; }
    public FlagTransform transform() { return this.transform; }
    public Direction facing() { return this.facing; }
    public boolean isVisible() { return this.visible; }

    public void setImageId(String value) { this.imageId = value == null ? "" : value; }
    public void setTransform(FlagTransform value) { this.transform = value; }
    public void setVisible(boolean value) { this.visible = value; }
    public void setFacing(Direction value) {
        this.facing = value != null && value.getAxis().isHorizontal() ? value : Direction.NORTH;
    }
    public void setFacingName(String value) { setFacing(Direction.byName(value)); }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", this.id);
        tag.putString("name", this.name);
        tag.putString("dimension", this.dimension.location().toString());
        tag.putLong("pole", this.pole.asLong());
        tag.putString("image", this.imageId);
        tag.putString("facing", this.facing.getName());
        FlagTransform t = this.transform;
        tag.putFloat("offsetX", t.offsetX()); tag.putFloat("offsetY", t.offsetY()); tag.putFloat("offsetZ", t.offsetZ());
        tag.putFloat("scale", t.scale()); tag.putFloat("yaw", t.yaw()); tag.putFloat("pitch", t.pitch()); tag.putFloat("roll", t.roll());
        tag.putFloat("waveAmplitude", t.waveAmplitude());
        tag.putInt("symmetry", t.symmetry().id());
        tag.putBoolean("visible", this.visible);
        return tag;
    }

    public static FlagRecord load(CompoundTag tag) {
        FlagRecord record = new FlagRecord(tag.getUUID("id"), tag.getString("name"),
                ResourceKey.create(Registries.DIMENSION, new ResourceLocation(tag.getString("dimension"))),
                net.minecraft.core.BlockPos.of(tag.getLong("pole")));
        record.imageId = tag.getString("image");
        // r06 and earlier had no orientation: those poles were always placed facing north.
        Direction savedFacing = Direction.byName(tag.getString("facing"));
        record.setFacing(savedFacing);
        float waveAmplitude = tag.contains("waveAmplitude")
                ? (float) FlagSoftWave.safeAmplitude(tag.getFloat("waveAmplitude"))
                : FlagTransform.DEFAULT_WAVE_AMPLITUDE;
        record.transform = new FlagTransform(tag.getFloat("offsetX"), tag.getFloat("offsetY"), tag.getFloat("offsetZ"),
                tag.contains("scale") ? tag.getFloat("scale") : 1.0F,
                tag.getFloat("yaw"), tag.getFloat("pitch"), tag.getFloat("roll"),
                waveAmplitude, FlagSymmetry.fromId(tag.getInt("symmetry")));
        // Pre-r33 records have no visibility field: only those use the configured
        // default. A saved true/false is authoritative and survives config changes.
        record.visible = tag.contains("visible") ? tag.getBoolean("visible")
                : com.yutong.flag.config.FlagConfig.defaultFlagVisible();
        return record;
    }
}

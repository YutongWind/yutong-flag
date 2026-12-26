package com.yutong.flag.logic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Minecraft-facing codec boundary; the edge rule and its tests stay independent of NBT classes. */
public final class FlagRedstoneNbt {
    private FlagRedstoneNbt() {}

    public static CompoundTag save(FlagRedstoneRule rule) {
        FlagRedstoneRule safe = rule == null ? FlagRedstoneRule.NONE : rule;
        CompoundTag tag = new CompoundTag();
        tag.put("rising", encode(safe.rising()));
        tag.put("falling", encode(safe.falling()));
        return tag;
    }

    public static FlagRedstoneRule load(CompoundTag tag) {
        if (tag == null) { return FlagRedstoneRule.NONE; }
        return new FlagRedstoneRule(decode(tag, "rising"), decode(tag, "falling"));
    }

    private static FlagRedstoneRule.Edge decode(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) { return FlagRedstoneRule.Edge.NONE; }
        CompoundTag entry = tag.getCompound(key);
        FlagRedstoneAction action = FlagRedstoneAction.fromId(entry.getInt("action"));
        var edge = new FlagRedstoneRule.Edge(action, entry.getDouble("distance"), entry.getDouble("duration"));
        return FlagRedstoneRule.validate(edge) == RequestResult.OK ? edge : FlagRedstoneRule.Edge.NONE;
    }

    private static CompoundTag encode(FlagRedstoneRule.Edge edge) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("action", edge.action().ordinal());
        tag.putDouble("distance", edge.distance());
        tag.putDouble("duration", edge.duration());
        return tag;
    }
}

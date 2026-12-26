package com.yutong.flag.network;

import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.FlagRedstoneRule;
import net.minecraft.network.FriendlyByteBuf;

/** Saves both edge rules atomically on one core; never carries a cached powered flag. */
public record FlagRedstonePacket(ControlTarget target, int risingAction, double risingDistance, double risingDuration,
                                 int fallingAction, double fallingDistance, double fallingDuration) {
    public static FlagRedstonePacket of(ControlTarget target, FlagRedstoneRule rule) {
        return new FlagRedstonePacket(target, rule.rising().action().ordinal(), rule.rising().distance(), rule.rising().duration(),
                rule.falling().action().ordinal(), rule.falling().distance(), rule.falling().duration());
    }

    public FlagRedstoneRule rule() {
        return new FlagRedstoneRule(
                new FlagRedstoneRule.Edge(com.yutong.flag.logic.FlagRedstoneAction.fromId(this.risingAction), this.risingDistance, this.risingDuration),
                new FlagRedstoneRule.Edge(com.yutong.flag.logic.FlagRedstoneAction.fromId(this.fallingAction), this.fallingDistance, this.fallingDuration));
    }

    public void encode(FriendlyByteBuf buf) {
        this.target.write(buf);
        buf.writeVarInt(this.risingAction); buf.writeDouble(this.risingDistance); buf.writeDouble(this.risingDuration);
        buf.writeVarInt(this.fallingAction); buf.writeDouble(this.fallingDistance); buf.writeDouble(this.fallingDuration);
    }

    public static FlagRedstonePacket decode(FriendlyByteBuf buf) {
        return new FlagRedstonePacket(ControlTarget.read(buf), buf.readVarInt(), buf.readDouble(), buf.readDouble(),
                buf.readVarInt(), buf.readDouble(), buf.readDouble());
    }
}

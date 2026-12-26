package com.yutong.flag.network;

import com.yutong.flag.logic.FlagSymmetry;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.FlagViewState;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

/** World display upsert/removal. This is public scene data, not an authorized console snapshot. */
public record FlagViewSyncPacket(UUID flagId, String dimension, boolean present, FlagViewState state) {
    public FlagViewSyncPacket {
        flagId = flagId == null ? new UUID(0L, 0L) : flagId;
        dimension = dimension == null ? "" : dimension;
        if (!present) { state = null; }
    }

    public static FlagViewSyncPacket upsert(FlagViewState state) {
        return new FlagViewSyncPacket(state.flagId(), state.dimension(), true, state);
    }

    public static FlagViewSyncPacket remove(UUID flagId, String dimension) {
        return new FlagViewSyncPacket(flagId, dimension, false, null);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.flagId);
        buf.writeUtf(this.dimension, 256);
        buf.writeBoolean(this.present);
        if (!this.present) { return; }
        FlagViewState view = this.state;
        buf.writeInt(view.poleX());
        buf.writeInt(view.poleY());
        buf.writeInt(view.poleZ());
        buf.writeUtf(view.imageId(), 64);
        FlagTransform transform = view.transform();
        buf.writeFloat(transform.offsetX());
        buf.writeFloat(transform.offsetY());
        buf.writeFloat(transform.offsetZ());
        buf.writeFloat(transform.scale());
        buf.writeFloat(transform.yaw());
        buf.writeFloat(transform.pitch());
        buf.writeFloat(transform.roll());
        buf.writeFloat(transform.waveAmplitude());
        buf.writeVarInt(transform.symmetry().id());
        buf.writeUtf(view.facing(), 16);
        buf.writeDouble(view.anchorY());
        buf.writeDouble(view.targetY());
        buf.writeBoolean(view.moving());
        buf.writeVarInt(view.remainingTicks());
    }

    public static FlagViewSyncPacket decode(FriendlyByteBuf buf) {
        UUID flagId = buf.readUUID();
        String dimension = buf.readUtf(256);
        if (!buf.readBoolean()) { return FlagViewSyncPacket.remove(flagId, dimension); }
        int poleX = buf.readInt();
        int poleY = buf.readInt();
        int poleZ = buf.readInt();
        String imageId = buf.readUtf(64);
        FlagTransform transform = new FlagTransform(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), FlagSymmetry.fromId(buf.readVarInt()));
        String facing = buf.readUtf(16);
        double anchorY = buf.readDouble();
        double targetY = buf.readDouble();
        boolean moving = buf.readBoolean();
        int remainingTicks = buf.readVarInt();
        FlagViewState state = new FlagViewState(flagId, dimension, poleX, poleY, poleZ, imageId, transform, facing,
                anchorY, targetY, moving, remainingTicks);
        // A malformed entry is ignored by the client; fail closed instead of putting it into scene state.
        return new FlagViewSyncPacket(flagId, dimension, FlagViewState.isValid(state), state);
    }
}

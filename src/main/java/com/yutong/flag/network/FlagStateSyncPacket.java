package com.yutong.flag.network;

import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.logic.RequestResult;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

/** Server-to-client reply tied to its exact target and, for uploads, to the transfer that caused it. */
public record FlagStateSyncPacket(ControlTarget target, FlagSnapshot snapshot, RequestResult lastResult, UUID uploadId) {
    public FlagStateSyncPacket {
        lastResult = lastResult == null ? RequestResult.INVALID_PARAMS : lastResult;
    }

    public void encode(FriendlyByteBuf buf) {
        this.target.write(buf);
        this.snapshot.write(buf);
        buf.writeVarInt(this.lastResult.ordinal());
        buf.writeBoolean(this.uploadId != null);
        if (this.uploadId != null) { buf.writeUUID(this.uploadId); }
    }

    public static FlagStateSyncPacket decode(FriendlyByteBuf buf) {
        ControlTarget target = ControlTarget.read(buf);
        FlagSnapshot snapshot = FlagSnapshot.read(buf);
        RequestResult result = RequestResult.fromId(buf.readVarInt());
        UUID uploadId = buf.readBoolean() ? buf.readUUID() : null;
        return new FlagStateSyncPacket(target, snapshot, result, uploadId);
    }
}

package com.yutong.flag.network;

import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.logic.RequestResult;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Server-to-client state update. Sent only after a request, never per tick.
 * lastResult describes that request so the GUI can report it while still
 * showing the fresh authoritative snapshot.
 */
public record FlagStateSyncPacket(BlockPos pos, FlagSnapshot snapshot, RequestResult lastResult) {
    public FlagStateSyncPacket {
        pos = pos.immutable();
        lastResult = lastResult == null ? RequestResult.INVALID_PARAMS : lastResult;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.pos);
        this.snapshot.write(buf);
        buf.writeVarInt(this.lastResult.ordinal());
    }

    public static FlagStateSyncPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        FlagSnapshot snapshot = FlagSnapshot.read(buf);
        RequestResult result = RequestResult.fromId(buf.readVarInt());
        return new FlagStateSyncPacket(pos, snapshot, result);
    }
}

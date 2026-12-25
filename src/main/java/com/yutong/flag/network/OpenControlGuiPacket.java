package com.yutong.flag.network;

import com.yutong.flag.logic.FlagSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Server-to-client: open the control screen with an authoritative snapshot. */
public record OpenControlGuiPacket(BlockPos pos, FlagSnapshot snapshot) {
    public OpenControlGuiPacket {
        pos = pos.immutable();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.pos);
        this.snapshot.write(buf);
    }

    public static OpenControlGuiPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        FlagSnapshot snapshot = FlagSnapshot.read(buf);
        return new OpenControlGuiPacket(pos, snapshot);
    }
}

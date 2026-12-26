package com.yutong.flag.network;

import com.yutong.flag.logic.ControlTarget;
import com.yutong.flag.logic.FlagSnapshot;
import net.minecraft.network.FriendlyByteBuf;

/** Server-to-client open request: core GUI or a panel hand. */
public record OpenControlGuiPacket(ControlTarget target, FlagSnapshot snapshot, boolean bound, int panelHand) {
    public void encode(FriendlyByteBuf buf) {
        this.target.write(buf);
        this.snapshot.write(buf);
        buf.writeBoolean(this.bound);
        buf.writeByte(this.panelHand);
    }

    public static OpenControlGuiPacket decode(FriendlyByteBuf buf) {
        // -1 denotes a local core console; hands are 0 (main) and 1 (off hand).
        return new OpenControlGuiPacket(ControlTarget.read(buf), FlagSnapshot.read(buf), buf.readBoolean(), buf.readByte());
    }
}

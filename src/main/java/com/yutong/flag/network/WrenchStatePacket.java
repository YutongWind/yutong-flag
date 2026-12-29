package com.yutong.flag.network;

import com.yutong.flag.logic.FlagConsoleInputs;
import com.yutong.flag.logic.FlagFacing;
import com.yutong.flag.logic.FlagRedstoneAction;
import com.yutong.flag.logic.FlagRedstoneRule;
import com.yutong.flag.logic.FlagSymmetry;
import com.yutong.flag.logic.FlagTemplate;
import com.yutong.flag.logic.FlagTransform;
import com.yutong.flag.logic.WrenchState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server-authoritative wrench session summary for the operator GUI. */
public record WrenchStatePacket(WrenchState state, boolean open) {
    public void encode(FriendlyByteBuf buf) {
        WrenchState s = state;
        buf.writeVarInt(s.radius());
        buf.writeBoolean(s.template() != null);
        if (s.template() != null) {
            FlagTemplate t = s.template();
            buf.writeUtf(t.imageId(), 128);
            FlagTransform f = t.transform();
            buf.writeFloat(f.offsetX()); buf.writeFloat(f.offsetY()); buf.writeFloat(f.offsetZ());
            buf.writeFloat(f.scale()); buf.writeFloat(f.yaw()); buf.writeFloat(f.pitch());
            buf.writeFloat(f.roll()); buf.writeFloat(f.waveAmplitude());
            buf.writeByte(f.symmetry().id());
            buf.writeByte(t.facing().id());
            buf.writeBoolean(t.visible());
            writeRule(buf, t.redstoneRule());
            writeInputs(buf, t.motionInputs());
        }
        buf.writeUtf(s.sourceName(), 128);
        buf.writeUtf(s.pendingToken(), 16);
        buf.writeUtf(s.pendingKind(), 16);
        buf.writeVarInt(s.pendingCount()); buf.writeVarInt(s.pendingSkipped());
        buf.writeVarInt(s.lineLength()); buf.writeVarInt(s.undoCount());
        buf.writeUtf(s.noticeKey(), 128); buf.writeUtf(s.noticeArg(), 128);
        buf.writeVarInt(s.noticeCount()); buf.writeVarInt(s.noticeSkipped()); buf.writeVarInt(s.lastCount());
        buf.writeBoolean(open);
    }

    public static WrenchStatePacket decode(FriendlyByteBuf buf) {
        int radius = buf.readVarInt();
        FlagTemplate template = null;
        if (buf.readBoolean()) {
            String image = buf.readUtf(128);
            FlagTransform f = new FlagTransform(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), FlagSymmetry.fromId(buf.readUnsignedByte()));
            FlagFacing facing = FlagFacing.fromId(buf.readUnsignedByte());
            boolean visible = buf.readBoolean();
            FlagRedstoneRule rule = readRule(buf);
            FlagConsoleInputs inputs = readInputs(buf);
            template = new FlagTemplate(image, f, facing, visible, rule, inputs);
        }
        WrenchState state = new WrenchState(radius, template, buf.readUtf(128), buf.readUtf(16),
                buf.readUtf(16), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(128), buf.readUtf(128), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        return new WrenchStatePacket(state, buf.readBoolean());
    }

    private static void writeInputs(FriendlyByteBuf buf, FlagConsoleInputs value) {
        buf.writeDouble(value.distance()); buf.writeDouble(value.duration()); buf.writeBoolean(value.up());
    }
    private static FlagConsoleInputs readInputs(FriendlyByteBuf buf) {
        return new FlagConsoleInputs(buf.readDouble(), buf.readDouble(), buf.readBoolean());
    }
    private static void writeEdge(FriendlyByteBuf buf, FlagRedstoneRule.Edge edge) {
        buf.writeEnum(edge.action()); buf.writeDouble(edge.distance()); buf.writeDouble(edge.duration());
    }
    private static FlagRedstoneRule.Edge readEdge(FriendlyByteBuf buf) {
        return new FlagRedstoneRule.Edge(buf.readEnum(FlagRedstoneAction.class), buf.readDouble(), buf.readDouble());
    }
    private static void writeRule(FriendlyByteBuf buf, FlagRedstoneRule rule) {
        writeEdge(buf, rule.rising()); writeEdge(buf, rule.falling());
    }
    private static FlagRedstoneRule readRule(FriendlyByteBuf buf) {
        return new FlagRedstoneRule(readEdge(buf), readEdge(buf));
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ModNetwork.client(ctx.get(), () -> com.yutong.flag.client.ClientPacketHandler.handleWrenchState(this));
    }
}

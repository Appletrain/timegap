package org.agmas.timegap.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.timegap.TimeGap;

/**
 * 过往投影环境音控制包：
 * start=true 开始循环；投影移除时 start=false 立即停止。
 */
public record AnchorAmbientPayload(int entityId, boolean start, double x, double y, double z)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<AnchorAmbientPayload> TYPE =
            new CustomPacketPayload.Type<>(TimeGap.id("anchor_ambient"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AnchorAmbientPayload> CODEC =
            StreamCodec.of(AnchorAmbientPayload::write, AnchorAmbientPayload::read);

    private static void write(RegistryFriendlyByteBuf buf, AnchorAmbientPayload p) {
        buf.writeVarInt(p.entityId);
        buf.writeBoolean(p.start);
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
    }

    private static AnchorAmbientPayload read(RegistryFriendlyByteBuf buf) {
        return new AnchorAmbientPayload(buf.readVarInt(), buf.readBoolean(),
                buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

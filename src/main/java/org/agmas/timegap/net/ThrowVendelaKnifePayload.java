package org.agmas.timegap.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.agmas.timegap.TimeGap;

/** 刺玫飞刀投掷触发包：无载荷，仅作信号。 */
public record ThrowVendelaKnifePayload() implements CustomPacketPayload {

    public static final Type<ThrowVendelaKnifePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(TimeGap.MOD_ID, "throw_vendela_knife"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ThrowVendelaKnifePayload> CODEC =
            StreamCodec.ofMember(
                    (packet, buf) -> { },
                    buf -> new ThrowVendelaKnifePayload()
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

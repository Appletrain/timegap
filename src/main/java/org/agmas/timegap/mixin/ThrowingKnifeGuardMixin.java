package org.agmas.timegap.mixin;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.init.ModItems;
import org.agmas.noellesroles.init.ModPacketsReciever;
import org.agmas.noellesroles.packet.TryThrowItemPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 飞刀冷却期间不允许投掷。
 * SRE 原版接收器里的冷却门禁方向是反的（剩余大于 20 tick 反而放行），这里在 HEAD 处直接拦死。
 * 只做减法：不属于本判定的情况一律不干预。
 */
@Mixin(ModPacketsReciever.class)
public abstract class ThrowingKnifeGuardMixin {

    @Inject(
            method = "(Lorg/agmas/noellesroles/packet/TryThrowItemPacket;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void timegap$blockThrowWhileOnCooldown(TryThrowItemPacket packet,
                                                          ServerPlayNetworking.Context context,
                                                          CallbackInfo ci) {
        ServerPlayer player = context.player();
        if (!player.getMainHandItem().is(ModItems.THROWING_KNIFE)) {
            return;
        }
        if (player.getCooldowns().isOnCooldown(ModItems.THROWING_KNIFE)) {
            ci.cancel();
        }
    }
}

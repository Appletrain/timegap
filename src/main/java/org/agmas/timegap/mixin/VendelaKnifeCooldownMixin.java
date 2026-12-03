package org.agmas.timegap.mixin;

import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.network.original.KnifeStabPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.timegap.init.ModItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 悬念近身捅人命中后进冷却。SRE 自带的 ThrowingKnifeCooldownMixin 在同一处只给
 * 原版飞刀加冷却，悬念是独立物品，得自己补一份，冷却值取原版刀的配置。
 */
@Mixin(KnifeStabPayload.Receiver.class)
public class VendelaKnifeCooldownMixin
{
    @Inject(method = "receive", at = @At("TAIL"))
    private void timegap$cooldown(KnifeStabPayload payload, ServerPlayNetworking.Context context, CallbackInfo ci)
    {
        ServerPlayer player = context.player();
        if (!player.getMainHandItem().is(ModItems.VENDELA_KNIFE))
        {
            return;
        }
        Integer ticks = GameConstants.ITEM_COOLDOWNS.get(TMMItems.KNIFE);
        player.getCooldowns().addCooldown(ModItems.VENDELA_KNIFE, ticks == null ? 600 : ticks);
    }
}

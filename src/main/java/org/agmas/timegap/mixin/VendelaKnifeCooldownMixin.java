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
 * 悬念近身捅人命中后进冷却。
 *
 * 注入点必须是 HEAD，且 method 必须写完整描述符：
 * - 只写 "receive" 会连桥接方法一起匹配，实际可能注到不执行的那份上，静默无效。
 * - SRE 自带的 PuppeteerBodyKnifePayloadMixin 也注 HEAD 且 cancellable，
 *   默认 priority 相同时谁先执行不确定；它一旦 cancel，排在其后的 HEAD 整段不跑。
 *   所以这里必须 priority = 900（数值小先应用），保证冷却先写。
 * - TAIL 只挂方法最后一条 return，投影路径被 PuppeteerBodyKnifePayloadMixin 在 HEAD 就 cancel 了，
 *   SRE 本体自己也有四处中途 return，全部绕过 TAIL。
 */
@Mixin(value = KnifeStabPayload.Receiver.class, priority = 900)
public class VendelaKnifeCooldownMixin
{
    @Inject(method = "receive(Lio/wifi/starrailexpress/network/original/KnifeStabPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At("HEAD"))
    private void timegap$cooldown(KnifeStabPayload payload, ServerPlayNetworking.Context context, CallbackInfo ci)
    {
        ServerPlayer player = context.player();
        if (player == null)
        {
            return;
        }
        if (!player.getMainHandItem().is(ModItems.VENDELA_KNIFE))
        {
            return;
        }
        Integer ticks = GameConstants.ITEM_COOLDOWNS.get(TMMItems.KNIFE);
        player.getCooldowns().addCooldown(ModItems.VENDELA_KNIFE, ticks == null ? 600 : ticks);
    }
}

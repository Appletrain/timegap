package org.agmas.timegap.mixin.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import org.agmas.timegap.init.ModItems;
import org.agmas.timegap.net.ThrowVendelaKnifePayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 按 Q（丢弃键）投掷悬念。与原版 ThrowItemMixin 同一拦点：LocalPlayer.drop 的 HEAD。
 */
@Mixin(LocalPlayer.class)
public class VendelaKnifeDropMixin
{
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
    public void timegap$drop(boolean all, CallbackInfoReturnable<Boolean> cir)
    {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (player.getMainHandItem().is(ModItems.VENDELA_KNIFE))
        {
            ClientPlayNetworking.send(new ThrowVendelaKnifePayload());
            cir.setReturnValue(false);
            cir.cancel();
        }
    }
}

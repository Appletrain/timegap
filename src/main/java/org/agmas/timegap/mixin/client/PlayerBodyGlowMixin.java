package org.agmas.timegap.mixin.client;

import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.timegap.cca.TimeGapComponents;
import org.agmas.timegap.cca.VendelaBodyComponent;
import io.wifi.starrailexpress.client.SREClient;
import org.agmas.timegap.game.roles.killer.VendelaRole;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 只对刺玫本人渲染尸体描边。
 * 走原版实体发光后处理，可见性绑定本地玩家，不影响其他客户端。
 */
@Mixin(Entity.class)
public abstract class PlayerBodyGlowMixin {

    private static final int TIMEGAP_VENDELA_OUTLINE_COLOR = 0x9C3A5A;

    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void timegap$vendelaBodyGlow(CallbackInfoReturnable<Boolean> cir) {
        if (timegap$shouldGlow()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void timegap$vendelaBodyGlowColor(CallbackInfoReturnable<Integer> cir) {
        if (timegap$shouldGlow()) {
            cir.setReturnValue(TIMEGAP_VENDELA_OUTLINE_COLOR);
        }
    }

    private boolean timegap$shouldGlow() {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof PlayerBodyEntity body)) {
            return false;
        }
        if (!self.level().isClientSide()) {
            return false;
        }
        Player viewer = Minecraft.getInstance().player;
        if (viewer == null) {
            return false;
        }
        VendelaBodyComponent comp = TimeGapComponents.getVendelaBody(body);
        return comp != null && comp.isGlowingFor(viewer.getUUID())
                && SREClient.isRole(VendelaRole.VENDELA);
    }
}

package org.agmas.timegap.mixin;

import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.agmas.timegap.init.ModItems;
import org.agmas.timegap.cca.TimeGapComponents;
import org.agmas.timegap.cca.VendelaBodyComponent;
import org.agmas.timegap.logic.VendelaCheck;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 刺玫对「标记可用」的尸体右键回收一把飞刀。
 * 条件不满足时一律放行原版逻辑（打开尸体容器），只做加法不做减法。
 */
@Mixin(PlayerBodyEntity.class)
public abstract class PlayerBodyInteractMixin {

    @Inject(method = "interactAt", at = @At("HEAD"), cancellable = true)
    private void timegap$vendelaLootKnife(Player player, Vec3 vec3, InteractionHand hand,
                                          CallbackInfoReturnable<InteractionResult> cir) {
        if (!(player instanceof ServerPlayer sp)) {
            return;
        }
        VendelaBodyComponent comp = TimeGapComponents.getVendelaBody((PlayerBodyEntity) (Object) this);
        if (comp == null || !comp.isGlowingFor(sp.getUUID()) || !VendelaCheck.isVendela(sp)) {
            return;
        }
        if (!comp.tryLoot()) {
            return;
        }
        ItemStack knife = ModItems.VENDELA_KNIFE.getDefaultInstance();
        if (!sp.getInventory().add(knife)) {
            sp.drop(knife, false);
        }
        sp.displayClientMessage(Component.translatable("message.timegap.vendela.looted"), true);
        cir.setReturnValue(InteractionResult.SUCCESS);
    }
}

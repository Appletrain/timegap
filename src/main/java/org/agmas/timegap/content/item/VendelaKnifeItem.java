package org.agmas.timegap.content.item;

import io.wifi.starrailexpress.SRE;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import io.wifi.starrailexpress.content.item.KnifeItem;
import io.wifi.starrailexpress.network.original.KnifeStabPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 刺玫的飞刀。右键蓄力只负责近身捅；投掷走 Q 键（VendelaKnifeDropMixin 拦截 LocalPlayer.drop），
 * 与原版飞刀的操作方式一致。
 */
public class VendelaKnifeItem extends KnifeItem {

    public VendelaKnifeItem(Properties properties) {
        super(properties);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level world, LivingEntity user, int remainingUseTicks) {
        if (user.isSpectator()) {
            return;
        }
        if (remainingUseTicks >= this.getUseDuration(stack, user) - 8) {
            return;
        }
        if (!(user instanceof Player attacker)) {
            return;
        }
        if (!world.isClientSide) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(world);
        SRERole role = game.getRole(attacker);
        if (role != null && !role.onUseKnife(attacker)) {
            return;
        }
        HitResult collision = getKnifeTarget(attacker);
        if (collision instanceof EntityHitResult entityHitResult) {
            Entity target = entityHitResult.getEntity();
            if (SRE.REPLAY_MANAGER != null) {
                SRE.REPLAY_MANAGER.recordItemUse(user.getUUID(), BuiltInRegistries.ITEM.getKey(this));
            }
            ClientPlayNetworking.send(new KnifeStabPayload(target.getId()));
            CrosshairaddonsCompat.onAttack(target);
        }
    }

    @Override
    public String getItemSkinType() {
        return "knife";
    }
}

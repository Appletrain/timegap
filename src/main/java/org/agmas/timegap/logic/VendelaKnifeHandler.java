package org.agmas.timegap.logic;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnDeathWithBody;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.agmas.timegap.TimeGap;
import org.agmas.timegap.cca.TimeGapComponents;
import org.agmas.timegap.cca.VendelaBodyComponent;
import org.agmas.timegap.game.roles.killer.VendelaRole;
import org.agmas.timegap.init.ModItems;

/**
 * 刺玫用飞刀击杀后：
 * 1. 清掉本飞刀冷却
 * 2. 给尸体挂上标记，15 秒后开始发光并允许回收
 * 判据认三种：本飞刀物品 id、timegap:vendela_knife_hit 兜底、原版 noellesroles:throwing_knife_hit（兼容旧刀）。
 */
public class VendelaKnifeHandler {

    public static void init() {
        OnDeathWithBody.EVENT.register((victim, killer, deathReason, body) -> {
            if (killer == null || body == null || deathReason == null) {
                return;
            }
            ResourceLocation knifeId = BuiltInRegistries.ITEM.getKey(ModItems.VENDELA_KNIFE);
            ResourceLocation selfHit = TimeGap.id("vendela_knife_hit");
            ResourceLocation legacyHit = ResourceLocation.fromNamespaceAndPath("noellesroles", "throwing_knife_hit");
            if (!deathReason.equals(knifeId) && !deathReason.equals(selfHit) && !deathReason.equals(legacyHit)) {
                return;
            }
            SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(killer.level());
            if (gameWorld == null || !gameWorld.isRole(killer, VendelaRole.VENDELA)) {
                return;
            }
            killer.getCooldowns().removeCooldown(ModItems.VENDELA_KNIFE);
            killer.getCooldowns().removeCooldown(org.agmas.noellesroles.init.ModItems.THROWING_KNIFE);

            VendelaBodyComponent comp = TimeGapComponents.getVendelaBody(body);
            if (comp != null) {
                comp.markKilledBy(killer.getUUID());
            }
        });
    }
}

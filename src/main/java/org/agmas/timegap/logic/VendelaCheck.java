package org.agmas.timegap.logic;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.agmas.timegap.game.roles.killer.VendelaRole;

/**
 * 统一判「这个人现在是不是刺玫」。
 * 投影转嫁、尸体发光、尸体回收共用这一道门，均已不再只比 UUID。
 */
public final class VendelaCheck {
    public static final ResourceLocation THROWING_KNIFE_HIT =
            ResourceLocation.fromNamespaceAndPath("noellesroles", "throwing_knife_hit");
    private static final ResourceLocation THROWING_KNIFE_ENTITY_ID =
            ResourceLocation.fromNamespaceAndPath("noellesroles", "throwing_knife");
    private static final ResourceLocation PUPPETEER_BODY_ENTITY_ID =
            ResourceLocation.fromNamespaceAndPath("noellesroles", "puppeteer_body");

    private VendelaCheck() {
    }

    @SuppressWarnings("unchecked")
    public static EntityType<? extends LivingEntity> puppeteerBodyType() {
        return (EntityType<? extends LivingEntity>) BuiltInRegistries.ENTITY_TYPE.getOptional(PUPPETEER_BODY_ENTITY_ID)
                .orElseThrow(() -> new IllegalStateException("Missing entity type " + PUPPETEER_BODY_ENTITY_ID));
    }

    public static boolean isThrowingKnife(Entity entity) {
        return entity != null && THROWING_KNIFE_ENTITY_ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }

    public static boolean isVendela(Player player) {
        if (player == null || player.level().isClientSide()) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && game.isRole(player, VendelaRole.VENDELA);
    }
}

package org.agmas.timegap.logic;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.world.entity.player.Player;
import org.agmas.timegap.game.roles.killer.VendelaRole;

/**
 * 统一判「这个人现在是不是刺玫」。
 * 投影转嫁、尸体发光、尸体回收共用这一道门，均已不再只比 UUID。
 */
public final class VendelaCheck {

    private VendelaCheck() {
    }

    public static boolean isVendela(Player player) {
        if (player == null || player.level().isClientSide()) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && game.isRole(player, VendelaRole.VENDELA);
    }
}

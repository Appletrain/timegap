package org.agmas.timegap;

import com.habitrain.core.api.role.v3.RoleBehaviorBootstrap;
import com.habitrain.core.api.role.v3.RoleBindings;
import io.wifi.starrailexpress.api.TMMRoles;
import org.agmas.timegap.cca.TimeGapComponents;
import org.agmas.timegap.content.item.RewindClockItem;
import org.agmas.timegap.game.roles.innocence.TimeSlotRole;
import org.agmas.timegap.game.roles.killer.VendelaRole;
import org.agmas.timegap.logic.AnchorReflectHandler;
import org.agmas.timegap.logic.TimeSlotAbilityHandler;
import org.agmas.timegap.logic.VendelaKnifeHandler;
import org.agmas.timegap.logic.VendelaProjectionHandler;
import org.agmas.timegap.shop.TimeGapShopHandler;

public final class RoleProvider implements RoleBehaviorBootstrap {
    @Override
    public boolean requiresClient() {
        return true;
    }

    @Override
    public void register(RoleBindings registrar) {
        registrar.bind(TimeSlotRole.TIME_SLOT);
        registrar.bind(VendelaRole.VENDELA);
    }

    @Override
    public void onCommitted() {
        TMMRoles.addRoleComponents(TimeGapComponents.TIME_SLOT_KEY);
        TMMRoles.addRoleComponents(TimeGapComponents.VENDELA_RECORD_KEY);
        TMMRoles.addRoleComponents(TimeGapComponents.ANCHOR_REFLECT_KEY);
        TimeGapShopHandler.init();
        TimeSlotAbilityHandler.init();
        VendelaKnifeHandler.init();
        VendelaProjectionHandler.init();
        AnchorReflectHandler.init();
        RewindClockItem.init();
    }
}

package org.agmas.timegap.init;

import org.agmas.timegap.game.roles.innocence.TimeSlotRole;
import org.agmas.timegap.game.roles.killer.VendelaRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ModRoles {
    private static final Logger LOGGER = LoggerFactory.getLogger("TimeGap-Roles");

    public static void init() {
        TimeSlotRole.init();
        VendelaRole.init();
        LOGGER.info("Registered roles: TIME_SLOT={}, VENDELA={}",
                TimeSlotRole.TIME_SLOT_ID, VendelaRole.VENDELA_ID);
    }
}
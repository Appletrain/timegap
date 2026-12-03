package org.agmas.timegap.game.roles.innocence;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import org.agmas.timegap.shop.TimeGapShopHandler;
import java.util.List;
import org.agmas.timegap.TimeGap;
import org.agmas.timegap.cca.TimeGapComponents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import net.minecraft.resources.ResourceLocation;

/**
 * 时隙 - 平民阵营
 * 只注册角色本体，能力待设计
 */
public class TimeSlotRole extends NormalRole {
    private static final Logger LOGGER = LoggerFactory.getLogger("TimeGap-TimeSlot");

    public static final ResourceLocation TIME_SLOT_ID = TimeGap.id("time_slot");
    public static final int TIME_SLOT_COLOR = new Color(140, 210, 220).getRGB();

    public static final SRERole TIME_SLOT;

    public TimeSlotRole(ResourceLocation identifier, int color, boolean isInnocent, boolean canUseKiller,
                        SRERole.MoodType moodType, int maxSprintTime, boolean canSeeTime) {
        super(identifier, color, isInnocent, canUseKiller, moodType, maxSprintTime, canSeeTime);
    }

    static {
        TIME_SLOT = TMMRoles.registerRole(new TimeSlotRole(
                TIME_SLOT_ID,
                TIME_SLOT_COLOR,
                true,           // isInnocent — 平民
                false,          // canUseKiller — 无刀
                SRERole.MoodType.REAL,
                TMMRoles.CIVILIAN.getMaxSprintTime(),
                false
        ).setComponentKey(TimeGapComponents.TIME_SLOT_KEY))
                .setCanSeeCoin(true)
                .setOccupiedRoleCount(1)
                .setCanBeRandomedByOtherRoles(false)
                .setDefaultMax(1)
                .setDefaultEnableChance(1500);
    }

    // 实例级覆写：RoleShopHandler 开局会 clear customEntries，实例方法优先于 map 不受影响
    @Override
    public List<ShopEntry> getShopEntries() {
        return TimeGapShopHandler.getTimeslotEntries();
    }

    public static void init() {
        LOGGER.info("Registered role: TIME_SLOT={}", TIME_SLOT_ID);
    }
}
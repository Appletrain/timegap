package org.agmas.timegap.game.roles.killer;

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
 * 刺玫 - 杀手阵营
 * 技能位：记录（普通键）+ 回溯（潜行+技能键），待能力实现
 */
public class VendelaRole extends NormalRole {
    private static final Logger LOGGER = LoggerFactory.getLogger("TimeGap-Vendela");

    public static final ResourceLocation VENDELA_ID = TimeGap.id("vendela");
    public static final int VENDELA_COLOR = new Color(70, 60, 120).getRGB();

    public static final SRERole VENDELA;

    public VendelaRole(ResourceLocation identifier, int color, boolean isInnocent, boolean canUseKiller,
                            SRERole.MoodType moodType, int maxSprintTime, boolean canSeeTime) {
        super(identifier, color, isInnocent, canUseKiller, moodType, maxSprintTime, canSeeTime);
    }

    static {
        VENDELA = TMMRoles.registerRole(new VendelaRole(
                VENDELA_ID,
                VENDELA_COLOR,
                false,          // isInnocent — 非平民
                true,           // canUseKiller — 杀手阵营，有刀
                SRERole.MoodType.FAKE,
                Integer.MAX_VALUE,
                true
        ).setComponentKey(TimeGapComponents.VENDELA_RECORD_KEY))
                .setCanSeeCoin(true)
                .setOccupiedRoleCount(1)
                .setCanBeRandomedByOtherRoles(false)
                .setDefaultMax(1)
                .setDefaultEnableChance(10000);   // 100%
    }

    // 实例级覆写：RoleShopHandler 开局会 clear customEntries，实例方法优先于 map 不受影响
    @Override
    public List<ShopEntry> getShopEntries() {
        return TimeGapShopHandler.getVendelaEntries();
    }

    public static void init() {
        LOGGER.info("Registered role: VENDELA={}", VENDELA_ID);
    }
}
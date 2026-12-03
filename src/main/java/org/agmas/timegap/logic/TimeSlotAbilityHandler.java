package org.agmas.timegap.logic;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeath;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.OnGameInitialized;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.timegap.TimeGap;
import org.agmas.timegap.cca.TimeGapComponents;
import org.agmas.timegap.cca.TimeSlotComponent;
import org.agmas.timegap.game.roles.innocence.TimeSlotRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 时隙能力：
 * 主动 - 技能键回到 5 秒前的位置；
 * 被动 - 受到致死伤害时（护盾之后），若技能可用则自动回溯、拦下这次死亡，并进入 5 秒缓刑；
 * 缓刑期间伤害来源死亡（判据只看来源死没死，不管谁杀的）即可存活；
 * 5 秒到期且来源仍活着（或本次死亡无来源），按原击杀方式补一次结算；
 * 缓刑期间若再次遭受致死伤害，不再回溯，直接死亡。
 * 只拦死亡判定，不额外造成伤害。
 */
public class TimeSlotAbilityHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("TimeGap-TimeSlot");
    public static final int COOLDOWN_TICKS = 3000; // 150 秒
    /** 缓刑时长：5 秒 */
    public static final int GRACE_TICKS = 100;

    private static final ResourceLocation SKILL_ID = TimeGap.id("time_slot_rewind");

    /** 一次缓刑记录：killerId 为 null 表示无伤害来源 */
    private record Pending(UUID victimId, UUID killerId, ResourceLocation reason, long expireTick) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    public static void init() {
        RoleSkill.Definition def = RoleSkill.skill(SKILL_ID, "skill.timegap.time_slot_rewind",
                        TimeSlotAbilityHandler::activeUse)
                .cooldownTicks(COOLDOWN_TICKS)
                .noAnnouncement()
                .build();
        RoleSkill.register(TimeSlotRole.TIME_SLOT, def);

        AfterShieldAllowPlayerDeath.EVENT.register(TimeSlotAbilityHandler::onLethalNoKiller);
        AfterShieldAllowPlayerDeathWithKiller.EVENT.register(TimeSlotAbilityHandler::onLethal);
        OnGameInitialized.EVENT.register(TimeSlotAbilityHandler::onGameInitialized);
        ServerTickEvents.END_SERVER_TICK.register(TimeSlotAbilityHandler::tick);
        LOGGER.info("TimeSlot abilities registered");
    }

    /** 主动：技能键回溯 */
    private static boolean activeUse(RoleSkill.RoleSkillContext ctx) {
        ServerPlayer sp = ctx.player();
        if (sp.isSpectator()) return false;
        TimeSlotComponent comp = TimeGapComponents.getTimeSlot(sp);
        if (comp == null) return false;
        boolean ok = comp.rewind();
        if (ok) {
            sp.displayClientMessage(Component.translatable("message.timegap.timeslot.rewind"), true);
        }
        return ok; // false 不进冷却
    }

    /** 被动：无来源版本（摔死、中毒、自杀式惩罚等） */
    private static boolean onLethalNoKiller(Player victim, ResourceLocation reason) {
        return onLethal(victim, null, reason);
    }

    /** 被动：致死伤害时回溯、拦下死亡并进入缓刑。返回 true 表示放行（正常死亡） */
    private static boolean onLethal(Player victim, Player killer, ResourceLocation reason) {
        if (!(victim instanceof ServerPlayer sp)) return true;
        SREGameWorldComponent world = SREGameWorldComponent.KEY.get(sp.level());
        if (world == null) return true;
        SRERole role = world.getRole(sp);
        if (role == null || !TimeSlotRole.TIME_SLOT_ID.equals(role.identifier())) return true;
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(sp);
        if (ability == null) return true;
        if (PENDING.containsKey(sp.getUUID())) return true; // 缓刑中再次致死：直接死，不再回溯
        if (!ability.canUseSkill(SKILL_ID)) return true; // 冷却中，正常死亡
        TimeSlotComponent comp = TimeGapComponents.getTimeSlot(sp);
        if (comp == null) return true;
        if (!comp.rewind()) return true;
        ability.setSkillCooldown(SKILL_ID, COOLDOWN_TICKS);
        MinecraftServer server = sp.level().getServer();
        if (server != null) {
            PENDING.put(sp.getUUID(), new Pending(sp.getUUID(),
                    killer == null ? null : killer.getUUID(), reason,
                    server.getTickCount() + GRACE_TICKS));
        }
        LOGGER.info("TimeSlot grace started for {} (killer={})", sp.getGameProfile().getName(),
                killer == null ? "none" : killer.getGameProfile().getName());
        return false; // 取消死亡
    }

    /** 每 tick 检查缓刑名单 */
    private static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        long now = server.getTickCount();
        Iterator<Pending> it = PENDING.values().iterator();
        while (it.hasNext()) {
            Pending p = it.next();
            ServerPlayer victim = server.getPlayerList().getPlayer(p.victimId());
            if (victim == null || !GameUtils.isPlayerAliveAndSurvival(victim)) {
                it.remove();
                continue;
            }
            ServerPlayer killer = p.killerId() == null ? null : server.getPlayerList().getPlayer(p.killerId());
            if (p.killerId() != null) {
                if (killer == null || !GameUtils.isPlayerAliveAndSurvival(killer)) {
                    it.remove(); // 来源已消除
                    LOGGER.info("TimeSlot grace survived for {}", victim.getGameProfile().getName());
                    continue;
                }
            }
            if (now < p.expireTick()) continue;
            it.remove();
            GameUtils.killPlayer(victim, true, killer, p.reason(), false);
            LOGGER.info("TimeSlot grace expired for {}", victim.getGameProfile().getName());
        }
    }

    /** 新一局开始：清空缓刑名单、重置倒走表限购标记 */
    private static void onGameInitialized(ServerLevel level) {
        PENDING.clear();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            TimeSlotComponent c = TimeGapComponents.getTimeSlot(p);
            if (c != null) {
                c.setClockBought(false);
            }
        }
    }
}

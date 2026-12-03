package org.agmas.timegap.logic;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.Noellesroles;
import org.agmas.noellesroles.init.ModEntities;
import org.agmas.noellesroles.utils.RoleUtils;
import org.agmas.timegap.cca.VendelaRecordComponent;
import org.agmas.timegap.content.entity.VendelaProjectionEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pro.fazeclan.river.stupid_express.constants.SERoles;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 刺玫投影会话。
 * 时之沙使用后生成投影，持续 15 秒；期间只记「谁被刺玫打中」，
 * 到点或刺玫死亡时统一结算：被刺玫打中的玩家直接以巫毒伤害死亡。
 * 无论是否真的杀到人，结算后 10 秒刺玫都变成失忆患者。
 */
public final class VendelaProjectionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("TimeGap");
    public static final int DURATION_TICKS = 300;
    // anchor_ambient.ogg 时长 5.799 秒（48kHz, granule 278374），按此对齐避免叠音
    public static final int SOUND_INTERVAL = 116;
    /** 结算后，刺玫变失忆患者的延迟（无论是否杀到人） */
    public static final int AMNESIAC_DELAY_TICKS = 200;

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Map<UUID, Integer> PENDING_AMNESIAC = new HashMap<>();

    private VendelaProjectionHandler() {
    }

    public static final class Session {
        public final UUID creator;
        public final ServerLevel level;
        public final Map<UUID, Boolean> victims = new LinkedHashMap<>();
        public final List<VendelaProjectionEntity> projections = new ArrayList<>();
        public int ticks;
        public boolean settled;

        public Session(UUID creator, ServerLevel level) {
            this.creator = creator;
            this.level = level;
        }
    }

    public static Session get(UUID creatorUuid) {
        return creatorUuid == null ? null : SESSIONS.get(creatorUuid);
    }

    /** 记录一次命中：victimUuid 是被投影者，hitByCreator 表示打它的是刺玫本人 */
    public static void mark(UUID creatorUuid, UUID victimUuid, boolean hitByCreator) {
        Session s = get(creatorUuid);
        if (s == null || s.settled || victimUuid == null) {
            return;
        }
        if (hitByCreator) {
            s.victims.put(victimUuid, Boolean.TRUE);
        } else {
            s.victims.putIfAbsent(victimUuid, Boolean.FALSE);
        }
    }

    /** 生成投影并开启会话，返回生成的投影数 */
    public static int start(ServerPlayer creator, List<VendelaRecordComponent.Snapshot> snapshots) {
        settle(creator.getUUID());

        ServerLevel level = creator.serverLevel();
        Session s = new Session(creator.getUUID(), level);
        for (VendelaRecordComponent.Snapshot snap : snapshots) {
            if (snap.uuid().equals(creator.getUUID())) {
                continue;
            }
            Player target = level.getServer().getPlayerList().getPlayer(snap.uuid());
            if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
                continue;
            }
            VendelaProjectionEntity proj = new VendelaProjectionEntity(ModEntities.PUPPETEER_BODY, level);
            proj.setPos(snap.x(), snap.y(), snap.z());
            proj.setYRot(snap.yaw());
            proj.setOwner(target);
            proj.setCreatorUuid(creator.getUUID());
            level.addFreshEntity(proj);
            s.projections.add(proj);
            s.victims.put(target.getUUID(), Boolean.FALSE);
        }
        SESSIONS.put(creator.getUUID(), s);
        LOGGER.info("Projection session started: {} projections for {}", s.projections.size(), creator.getName().getString());
        return s.projections.size();
    }

    /** 结算并清理：被刺玫打中的玩家以巫毒伤害死亡；结算即开始失忆倒计时 */
    public static void settle(UUID creatorUuid) {
        Session s = creatorUuid == null ? null : SESSIONS.remove(creatorUuid);
        if (s == null || s.settled) {
            return;
        }
        s.settled = true;
        for (VendelaProjectionEntity proj : s.projections) {
            if (!proj.isRemoved()) {
                proj.discard();
            }
        }
        int killed = 0;
        for (Map.Entry<UUID, Boolean> e : s.victims.entrySet()) {
            if (!Boolean.TRUE.equals(e.getValue())) {
                continue;
            }
            ServerPlayer victim = s.level.getServer().getPlayerList().getPlayer(e.getKey());
            if (victim == null || !GameUtils.isPlayerAliveAndSurvival(victim)) {
                continue;
            }
            GameUtils.forceKillPlayer(victim, true, null, Noellesroles.id("voodoo"));
            killed++;
        }
        ServerPlayer creator = s.level.getServer().getPlayerList().getPlayer(s.creator);
        if (creator != null) {
            PENDING_AMNESIAC.put(s.creator, AMNESIAC_DELAY_TICKS);
            LOGGER.info("Amnesiac countdown started for {} (killed {} targets)", creator.getName().getString(), killed);
        }
        LOGGER.info("Projection session settled: {} targets killed", killed);
    }

    /** 只清场不结算：删掉投影与会话，不杀人。用于开局与结束 */
    public static void clearOnly(UUID creatorUuid) {
        Session s = creatorUuid == null ? null : SESSIONS.remove(creatorUuid);
        if (s == null) {
            return;
        }
        s.settled = true;
        for (VendelaProjectionEntity proj : s.projections) {
            if (!proj.isRemoved()) {
                proj.discard();
            }
        }
        PENDING_AMNESIAC.remove(creatorUuid);
    }

    /** 清空背包并变成失忆患者（失忆患者无初始物品，不补发） */
    public static void becomeAmnesiac(ServerPlayer p) {
        // 先取角色并判空，确认能换了再动背包。
        // 否则一旦 AMNESIAC 为 null 直接 return，就会出现「包清了、人还是刺玫」
        SRERole amnesiac = SERoles.AMNESIAC;
        if (amnesiac == null) {
            LOGGER.warn("SERoles.AMNESIAC is null, cannot change role");
            return;
        }
        var inv = p.getInventory();
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            inv.setItem(slot, ItemStack.EMPTY);
        }
        RoleUtils.changeRole(p, amnesiac, false);
        p.displayClientMessage(Component.translatable("message.timegap.vendela.amnesiac"), true);
        LOGGER.info("Became amnesiac: {}", p.getName().getString());
    }

    private static void tickPendingAmnesiac(MinecraftServer server) {
        if (PENDING_AMNESIAC.isEmpty()) {
            return;
        }
        for (UUID id : new ArrayList<>(PENDING_AMNESIAC.keySet())) {
            int left = PENDING_AMNESIAC.get(id) - 1;
            if (left > 0) {
                PENDING_AMNESIAC.put(id, left);
                continue;
            }
            PENDING_AMNESIAC.remove(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                continue;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(p.level());
            if (game != null && !game.isRunning()) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            becomeAmnesiac(p);
        }
    }

    /** 新一局开始：清空所有会话与所有在线玩家的位置记录 */
    public static void resetOnGameStart(ServerLevel level) {
        for (UUID id : new ArrayList<>(SESSIONS.keySet())) {
            clearOnly(id);
        }
        PENDING_AMNESIAC.clear();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            VendelaRecordComponent c = org.agmas.timegap.cca.TimeGapComponents.getRecord(p);
            if (c != null) {
                c.init();
            }
        }
        LOGGER.info("Vendela record reset on game start");
    }

    public static void resetOnGameEnd(ServerLevel level, SREGameWorldComponent game) {
        for (UUID id : new ArrayList<>(SESSIONS.keySet())) {
            clearOnly(id);
        }
        PENDING_AMNESIAC.clear();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            VendelaRecordComponent c = org.agmas.timegap.cca.TimeGapComponents.getRecord(p);
            if (c != null) {
                c.init();
            }
        }
        LOGGER.info("Vendela cleanup on game end");
    }

    public static void init() {
        io.wifi.starrailexpress.event.OnGameInitialized.EVENT.register(VendelaProjectionHandler::resetOnGameStart);
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register(VendelaProjectionHandler::resetOnGameEnd);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickPendingAmnesiac(server);
            if (SESSIONS.isEmpty()) {
                return;
            }
            for (UUID id : new ArrayList<>(SESSIONS.keySet())) {
                Session s = SESSIONS.get(id);
                if (s == null) {
                    continue;
                }
                ServerPlayer creator = server.getPlayerList().getPlayer(id);
                SREGameWorldComponent game = creator == null ? null : SREGameWorldComponent.KEY.get(creator.level());
                if (creator == null || (game != null && !game.isRunning())
                        || !GameUtils.isPlayerAliveAndSurvival(creator)) {
                    settle(id);
                    continue;
                }
                if (++s.ticks >= DURATION_TICKS) {
                    settle(id);
                }
            }
        });
    }
}

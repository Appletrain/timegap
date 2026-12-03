package org.agmas.timegap.logic;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.timegap.cca.AnchorReflectComponent;
import org.agmas.timegap.cca.TimeGapComponents;
import org.agmas.timegap.content.entity.AnchorReflectEntity;
import org.agmas.timegap.game.roles.killer.VendelaRole;
import org.agmas.noellesroles.init.ModEntities;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 刺玫被动「过往」主逻辑。
 * 安全时间结束后开始：锚定随机存活非杀手玩家在那刻的坐标；
 * 刺玫 15 格内靠近锚点生成目标投影（一轮一次）；
 * 打投影伤害折射给本体；60 秒轮末必重新锚定。
 */
public final class AnchorReflectHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("TimeGap");

    private AnchorReflectHandler() {
    }

    public static void init() {
        io.wifi.starrailexpress.event.OnGameInitialized.EVENT.register(level -> resetAll(level));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> resetAll(level));
        ServerTickEvents.END_SERVER_TICK.register(AnchorReflectHandler::tick);
        // SRE 拦截了原版左键攻击：只有 IsPlayerPunchable 认可的实体才会被命中，投影需显式放行
        io.wifi.starrailexpress.event.IsPlayerPunchable.EVENT.register(
                entity -> entity instanceof AnchorReflectEntity);
        LOGGER.info("AnchorReflectHandler initialized");
    }

    private static void resetAll(ServerLevel level) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            AnchorReflectComponent c = TimeGapComponents.getAnchorReflect(p);
            if (c != null) {
                c.clearAnchor();
            }
        }
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            AnchorReflectComponent comp = TimeGapComponents.getAnchorReflect(p);
            if (comp == null) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            SREGameWorldComponent game = SREGameWorldComponent.getInstance(p);
            if (game == null || !game.isRunning()) {
                comp.clearAnchor();
                continue;
            }
            if (!(game.getRole(p) instanceof VendelaRole)) {
                comp.clearAnchor();
                continue;
            }
            // 安全时间：整轮暂停，不锚定不倒计时
            if (p.hasEffect(ModEffects.SAFE_TIME)) {
                continue;
            }
            // 1) 无锚点：立即锚定（随机存活非杀手玩家，记录此刻坐标）
            if (!comp.hasAnchor()) {
                tryAnchor(p, game, comp);
                continue;
            }
            // 2) 轮末：重新锚定（下一 tick 走上面分支），并清理旧投影
            if (comp.isExpired()) {
                discardProjector(server, comp);
                comp.clearAnchor();
                continue;
            }
            comp.tickDown();
            // 3) 本体消失：本轮作废
            ServerPlayer target = server.getPlayerList().getPlayer(comp.getTargetUuid());
            if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
                discardProjector(server, comp);
                comp.clearAnchor();
                continue;
            }
            // 4) 生成投影：刺玫靠近锚点 15 格内，一轮一次
            if (!comp.isProjectorSpawned()) {
                double d2 = p.distanceToSqr(comp.getAx(), comp.getAy(), comp.getAz());
                if (d2 <= AnchorReflectComponent.TRIGGER_DISTANCE * AnchorReflectComponent.TRIGGER_DISTANCE) {
                    spawnProjector(p, target, comp);
                }
            }
        }
    }

    private static void tryAnchor(ServerPlayer vendela, SREGameWorldComponent game, AnchorReflectComponent comp) {
        List<ServerPlayer> pool = new ArrayList<>();
        for (ServerPlayer other : vendela.serverLevel().getServer().getPlayerList().getPlayers()) {
            if (other == vendela) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            if (game.isKillerTeam(other)) {
                continue;
            }
            pool.add(other);
        }
        if (pool.isEmpty()) {
            return; // 没有合适目标，下 tick 重试
        }
        ServerPlayer picked = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        comp.setAnchor(picked.getUUID(), picked.getX(), picked.getY(), picked.getZ());
        LOGGER.info("Anchor set: {} -> {} at ({}, {}, {})",
                vendela.getName().getString(), picked.getName().getString(),
                String.format("%.1f", picked.getX()), String.format("%.1f", picked.getY()), String.format("%.1f", picked.getZ()));
    }

    private static void spawnProjector(ServerPlayer vendela, ServerPlayer target, AnchorReflectComponent comp) {
        ServerLevel level = vendela.serverLevel();
        AnchorReflectEntity proj = new AnchorReflectEntity(ModEntities.PUPPETEER_BODY, level);
        proj.setPos(comp.getAx(), comp.getAy(), comp.getAz());
        proj.setYRot(0.0f);
        proj.setOwner(target);
        proj.setCreatorUuid(vendela.getUUID());
        level.addFreshEntity(proj);
        proj.startAmbient();
        comp.markProjectorSpawned(proj.getId());
        LOGGER.info("Anchor projector spawned for {} near anchor of {}",
                vendela.getName().getString(), target.getName().getString());
    }

    private static void discardProjector(MinecraftServer server, AnchorReflectComponent comp) {
        int id = comp.getProjectorEntityId();
        if (id < 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity e = level.getEntity(id);
            if (e != null) {
                e.discard();
                break;
            }
        }
    }
}

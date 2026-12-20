package org.agmas.timegap.content.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import org.agmas.noellesroles.content.entity.PuppeteerBodyEntity;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.index.TMMItems;
import org.agmas.noellesroles.init.ModItems;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import org.agmas.timegap.net.AnchorAmbientPayload;
import org.agmas.timegap.logic.VendelaCheck;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.UUID;

/**
 * 过往投影：外观为目标玩家，生成在锚点坐标。
 * 被打不消失；只有刺玫的飞刀与SRE武器伤害折射给本体（走正常伤害流程，护盾可正常抵挡），左键与旁人伤害无效。
 *   左键/箭/爆炸    走 hurt，原样转嫁
 *   SRE 刀右键      走 playerHurt(PUPPETEER_KNIFE)，对本体走正常击杀流程
 *   SRE 枪          走 playerHurt(PUPPETEER_GUN)，同上
 * 本体死亡/离线时投影立即消失。
 */
public class AnchorReflectEntity extends PuppeteerBodyEntity {

    private static final Logger LOGGER = LoggerFactory.getLogger("TimeGap-AnchorReflect");

    private UUID creatorUuid;

    public AnchorReflectEntity(EntityType<? extends LivingEntity> entityType, Level level) {
        super(entityType, level);
    }

    public void setCreatorUuid(UUID uuid) {
        this.creatorUuid = uuid;
    }

    public UUID getCreatorUuid() {
        return this.creatorUuid;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            return;
        }
        if (this.isRemoved()) {
            return;
        }
        // 本体不存活则投影立即消失
        Optional<UUID> oid = this.getOwnerUuid();
        ServerPlayer owner = oid.flatMap(u -> {
            if (this.level() instanceof ServerLevel sl) {
                ServerPlayer p = sl.getServer().getPlayerList().getPlayer(u);
                return java.util.Optional.ofNullable(p);
            }
            return java.util.Optional.empty();
        }).orElse(null);
        if (owner == null || !owner.isAlive()) {
            this.discard();
            return;
        }
    }

    /** 任何伤害命中即消失；刺玫的飞刀额外把击杀转嫁给本体（走正规流程，护盾可挡） */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide()) {
            return false;
        }
        LOGGER.info("Reflect hurt: src={} direct={} amt={}", source, source.getDirectEntity(), amount);
        boolean reflect = false;
        Player knifeKiller = null;
        if (source.getDirectEntity() instanceof Projectile knife
                && VendelaCheck.isThrowingKnife(knife)
                && knife.getOwner() instanceof Player p) {
            knifeKiller = p;
            reflect = VendelaCheck.isVendela(p);
        }
        if (reflect) {
            Optional<UUID> oid = this.getOwnerUuid();
            if (oid.isPresent() && this.level() instanceof ServerLevel sl) {
                ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(oid.get());
                if (owner != null && owner.isAlive()) {
                    GameUtils.killPlayer(owner, true, knifeKiller, VendelaCheck.THROWING_KNIFE_HIT);
                }
            }
        }
        this.discard();
        return true;
    }

    /** SRE 武器（刀右键/枪/飞刀戳）：打中即消失；刺玫本人触发则把击杀转嫁给本体（正规流程，护盾可挡、有尸体） */
    @Override
    public boolean playerHurt(Player player, ResourceLocation deathReason) {
        if (this.level().isClientSide()) {
            return false;
        }
        LOGGER.info("Reflect playerHurt: by={} reason={}", player, deathReason);
        boolean reflect = VendelaCheck.isVendela(player);
        if (reflect) {
            Optional<UUID> oid = this.getOwnerUuid();
            if (oid.isPresent() && this.level() instanceof ServerLevel sl) {
                ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(oid.get());
                if (owner != null && owner.isAlive()) {
                    ResourceLocation reason = GameConstants.DeathReasons.PUPPETEER_GUN.equals(deathReason)
                            ? GameConstants.DeathReasons.GUN_SHOT
                            : GameConstants.DeathReasons.KNIFE;
                    GameUtils.killPlayer(owner, true, player, reason);
                }
            }
        }
        // 飞刀捅投影：SRE 的 mixin 只把冷却写进原版刀，飞刀自己的条在这里补
        if (player != null && player.getMainHandItem().is(ModItems.THROWING_KNIFE)) {
            Integer cdk = GameConstants.ITEM_COOLDOWNS.get(TMMItems.KNIFE);
            player.getCooldowns().addCooldown(ModItems.THROWING_KNIFE, cdk == null ? 600 : cdk);
        }
        this.discard();
        return true;
    }
    /** 客户端循环音效：生成时由 Handler 调用 */
    public void startAmbient() {
        broadcastAmbient(true);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        if (!this.level().isClientSide()) {
            broadcastAmbient(false);
        }
    }

    private void broadcastAmbient(boolean start) {
        if (this.level() instanceof ServerLevel sl) {
            AnchorAmbientPayload payload = new AnchorAmbientPayload(this.getId(), start,
                    this.getX(), this.getY(), this.getZ());
            for (ServerPlayer p : sl.players()) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

}

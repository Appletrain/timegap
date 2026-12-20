package org.agmas.timegap.content.entity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import org.agmas.noellesroles.content.entity.PuppeteerBodyEntity;
import org.agmas.timegap.init.ModSounds;
import org.agmas.timegap.logic.VendelaProjectionHandler;
import org.agmas.timegap.logic.VendelaCheck;

import java.util.UUID;

/**
 * 刺玫的时间投影。
 * 外观复用傀儡实体（所有人可见），被打中即消失，是否计入结算取决于伤害来源。
 * 结算判据：来源是刺玫本人，不分武器。
 *   左键      走 hurt，directEntity 是玩家本人，不计
 *   飞刀投掷  走 hurt，directEntity 是 ThrowingKnifeEntity，owner 是刺玫则计
 *   右键刀    走 playerHurt(PUPPETEER_KNIFE)
 *   飞刀近战戳 走同一个 KnifeStabPayload
 *   枪       走 playerHurt(PUPPETEER_GUN)
 *   环境伤害  directEntity 为 null，不计
 */
public class VendelaProjectionEntity extends PuppeteerBodyEntity {

    private UUID creatorUuid;
    private int soundTimer;

    public VendelaProjectionEntity(EntityType<? extends LivingEntity> entityType, Level level) {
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
        VendelaProjectionHandler.Session session = VendelaProjectionHandler.get(this.creatorUuid);
        if (session == null || session.settled) {
            this.discard();
            return;
        }
        if (++this.soundTimer >= VendelaProjectionHandler.SOUND_INTERVAL) {
            this.soundTimer = 0;
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.ANCHOR_AMBIENT, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide()) {
            return false;
        }
        boolean counted = false;
        if (source.getDirectEntity() instanceof Projectile knife && VendelaCheck.isThrowingKnife(knife)) {
            Entity knifeOwner = knife.getOwner();
            counted = knifeOwner instanceof Player knifePlayer && VendelaCheck.isVendela(knifePlayer);
        }
        VendelaProjectionHandler.mark(this.creatorUuid, this.getOwnerUuid().orElse(null), counted);
        this.discard();
        return true;
    }

    @Override
    public boolean playerHurt(Player player, ResourceLocation deathReason) {
        if (this.level().isClientSide()) {
            return false;
        }
        boolean counted = VendelaCheck.isVendela(player);
        VendelaProjectionHandler.mark(this.creatorUuid, this.getOwnerUuid().orElse(null), counted);
        this.discard();
        return true;
    }
}

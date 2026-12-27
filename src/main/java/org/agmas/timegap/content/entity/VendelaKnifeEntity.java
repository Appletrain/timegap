package org.agmas.timegap.content.entity;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import org.agmas.timegap.game.roles.killer.VendelaRole;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.agmas.timegap.TimeGap;
import org.agmas.timegap.init.ModItems;
import org.agmas.noellesroles.content.entity.PuppeteerBodyEntity;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/**
 * 刺玫的飞刀实体。无重力、不可拾取、8 秒自毁、命中玩家直接处决。
 * 撞墙反弹三次，靠 tick 里的方块内检测捕获。
 */
public class VendelaKnifeEntity extends AbstractArrow {

    /** 首次反弹那刻的 tickCount，客户端渲染用它起算旋转。 */
    private static final EntityDataAccessor<Integer> DATA_BOUNCE_TICK =
            SynchedEntityData.defineId(VendelaKnifeEntity.class, EntityDataSerializers.INT);

    private ItemStack it = null;
    private UUID ownerUuid = null;

    private static final double BOUNCE_DAMPING = 0.6D;
    private static final int MAX_BOUNCE = 3;
    private static final int BOUNCE_COOLDOWN_TICKS = 0;
    private static final double PUSH_OUT = 0.0D;

    private int bounceCount = 0;
    private int lastBounceTick = -100;
    /** super.tick() 之前记下的真实飞行方向：inGround 之后原版会把速度改写成近乎零。 */
    private Vec3 lastMotion = Vec3.ZERO;

    public VendelaKnifeEntity(EntityType<? extends AbstractArrow> entityType, Level level) {
        super(entityType, level);
        it = ModItems.VENDELA_KNIFE.getDefaultInstance();
        this.setNoGravity(true);
        this.pickup = AbstractArrow.Pickup.DISALLOWED;
    }

    public VendelaKnifeEntity(EntityType<? extends AbstractArrow> entityType, LivingEntity livingEntity, Level level,
                              ItemStack itemStack) {
        super(entityType, livingEntity, level, itemStack, null);
        it = itemStack.copy();
        if (livingEntity != null) {
            this.ownerUuid = livingEntity.getUUID();
        }
        this.setNoGravity(true);
        this.pickup = AbstractArrow.Pickup.DISALLOWED;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BOUNCE_TICK, 0);
    }

    public boolean isBounced() {
        return this.entityData.get(DATA_BOUNCE_TICK) > 0;
    }

    public int getBounceTick() {
        return this.entityData.get(DATA_BOUNCE_TICK);
    }

    @Override
    protected boolean tryPickup(Player player) {
        return false;
    }

    @Override
    public void playerTouch(Player player) {
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public void tick() {
        // 先留一份真实速度：原版一旦判 inGround 就会把速度改写/归零
        if (!this.inGround) {
            Vec3 mv = this.getDeltaMovement();
            if (mv.lengthSqr() > 1.0E-6D) {
                this.lastMotion = mv;
            }
        }
        // 弹过之后就不再让本 tick 走进原版的 inGround 早退分支。
        // 客户端的位置全靠服务端同步包推，它自己一旦卡在 inGround，tick 直接跳过移动，看着就是不弹。
        // 服务端靠 bt 同步；客户端无条件清，否则本地 tick 直接早退，视觉钉在墙上
        if (this.entityData.get(DATA_BOUNCE_TICK) != 0 || this.level().isClientSide) {
            this.inGround = false;
            this.inGroundTime = 0;
        }
        super.tick();
        // 原版 tick 的方块内检测已把 inGround 设真，这里接住它算反射
        if (this.inGround) {
            tryBounce();
        }
        if (this.level().isClientSide && Math.random() < 0.2) {
            this.level().addParticle(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }
        if (this.level().isClientSide && this.tickCount <= 40) {
            TimeGap.LOGGER.info("[knife-c] t={} ig={} rm={} pos={} v={} bt={}",
                    this.tickCount, this.inGround, this.isRemoved(), this.position(), this.getDeltaMovement(),
                    this.entityData.get(DATA_BOUNCE_TICK));
        }
        if (this.tickCount > 20 * 8) {
            if (!this.level().isClientSide) {
                TimeGap.LOGGER.info("[knife] discard timeout t={} pos={}", this.tickCount, this.position());
            }
            this.remove(RemovalReason.DISCARDED);
        }
    }

    private void tryBounce() {
        Vec3 v = this.lastMotion;
        if (v.lengthSqr() < 1.0E-6D) {
            return;
        }
        Vec3 dir = v.normalize();
        Vec3 from = this.position();
        BlockHitResult hit = this.level().clip(new ClipContext(from, from.add(dir.scale(1.0D)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 n;
        if (hit.getType() == HitResult.Type.BLOCK) {
            Direction d = hit.getDirection();
            n = new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
        } else {
            n = dir.scale(-1.0D);
        }
        doBounce(v, n);
    }

    /** 沿法线一步步挪，直到实体不再和方块重叠。0.25 往往不够，第二次命中时人已经在方块里。 */
    private void pushOutOfBlocks(Vec3 n) {
        if (this.level().noCollision(this, this.getBoundingBox())) {
            return;
        }
        for (int i = 0; i < 24; i++) {
            this.setPos(this.getX() + n.x * 0.1D, this.getY() + n.y * 0.1D, this.getZ() + n.z * 0.1D);
            if (this.level().noCollision(this, this.getBoundingBox())) {
                return;
            }
        }
    }

    /** 反射核心：两端都算，只把日志与音效留在服务端。 */
    private void doBounce(Vec3 v, Vec3 n) {
        if (this.bounceCount >= MAX_BOUNCE) {
            // 撞满上限后原地悬空等到超时像 bug 不像设计，第四次撞上方块直接收掉；两端同删，客户端不留残影
            if (!this.level().isClientSide) {
                TimeGap.LOGGER.info("[knife] bounce limit reached, discard pos={}", this.position());
            }
            this.remove(RemovalReason.DISCARDED);
            return;
        }
        if (this.tickCount - this.lastBounceTick < BOUNCE_COOLDOWN_TICKS) {
            return;
        }
        Vec3 r = v.subtract(n.scale(2.0D * v.dot(n))).scale(BOUNCE_DAMPING);
        // 正撞时反射分量会被衰减吃光，单独给一个沿法线的基础退让，否则贴墙抖
        if (r.lengthSqr() < 4.0E-4D) {
            r = n.scale(v.length() * BOUNCE_DAMPING);
        }
        if (r.lengthSqr() < 1.0E-6D) {
            return;
        }
        this.setPos(this.getX() + n.x * PUSH_OUT, this.getY() + n.y * PUSH_OUT, this.getZ() + n.z * PUSH_OUT);
        this.pushOutOfBlocks(n);
        this.inGround = false;
        this.inGroundTime = 0;
        this.setDeltaMovement(r);
        this.hurtMarked = true;
        // 反弹后朝向改成新飞行方向：投出去那一下朝向由 shootFromRotation 给定，之后不放任它停在旧角度
        // 照抄 Projectile.shoot 的约定：yaw = atan2(x, z)，pitch = atan2(y, 水平距离)，两者都不取负
        this.setYRot((float) (Mth.atan2(r.x, r.z) * (180.0D / Math.PI)));
        this.setXRot((float) (Mth.atan2(r.y, r.horizontalDistance()) * (180.0D / Math.PI)));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
        this.bounceCount++;
        this.lastBounceTick = this.tickCount;
        if (this.entityData.get(DATA_BOUNCE_TICK) == 0) {
            this.entityData.set(DATA_BOUNCE_TICK, this.tickCount);
        }
        if (!this.level().isClientSide) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.8F, 1.2F);
            TimeGap.LOGGER.info("[knife] bounce #{} v={} n={} r={}", this.bounceCount, v, n, r);
        }
    }

    /** 方块命中完全自己接管：不调 super，避开原版那套把速度置零并落地的处理。 */
    @Override
    protected void onHitBlock(BlockHitResult blockHitResult) {
        Vec3 v = this.lastMotion;
        if (v.lengthSqr() < 1.0E-6D) {
            v = this.getDeltaMovement();
        }
        Direction d = blockHitResult.getDirection();
        Vec3 n = new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
        Vec3 loc = blockHitResult.getLocation();
        this.setPos(loc.x, loc.y, loc.z);
        if (!this.level().isClientSide) {
            TimeGap.LOGGER.info("[knife] onHitBlock v={} n={} removed={}", v, n, this.isRemoved());
        }
        doBounce(v, n);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.isRemoved()) {
            TimeGap.LOGGER.info("[knife] REMOVED side={} t={} reason={} pos={}",
                    this.level().isClientSide ? "C" : "S", this.tickCount, reason, this.position());
        }
        super.remove(reason);
    }

    @Override
    protected void onHitEntity(EntityHitResult entityHitResult) {
        super.onHitEntity(entityHitResult);
        Player owner = getOwner() instanceof Player p ? p : null;
        if (owner == null && ownerUuid != null && this.level() instanceof ServerLevel serverLevel) {
            owner = serverLevel.getServer().getPlayerList().getPlayer(ownerUuid);
        }
        Entity hitEntity = entityHitResult.getEntity();
        // 傀儡不是玩家，走它自己的 playerHurt 入口；这条不经过 SRE 的玩家击杀链
        if (hitEntity instanceof PuppeteerBodyEntity puppet) {
            if (owner != null && !this.level().isClientSide) {
                puppet.playerHurt(owner, org.agmas.timegap.logic.VendelaCheck.THROWING_KNIFE_HIT);
                this.remove(RemovalReason.KILLED);
            }
            return;
        }
        if (hitEntity instanceof ServerPlayer serverPlayer) {
            if (owner == null || !serverPlayer.getUUID().equals(owner.getUUID())) {
                Vec3 location = entityHitResult.getLocation();
                ServerLevel serverLevel = serverPlayer.serverLevel();
                serverLevel.sendParticles(ParticleTypes.CRIT, location.x, location.y + 1.25f, location.z, 10,
                        0.3, 0.3, 0.3, 0.15);
                playImpactSound(serverLevel, location, owner instanceof ServerPlayer shooter ? shooter : serverPlayer);
                // 用原版飞刀的死亡原因：误杀惩罚只在白名单内结算，自定义 id 会被第一道门挡掉
                ResourceLocation deathReason = org.agmas.timegap.logic.VendelaCheck.THROWING_KNIFE_HIT;
                ServerPlayer killer = owner instanceof ServerPlayer sp ? sp : null;
                GameUtils.killPlayer(serverPlayer, true, killer, deathReason);
                // 刺玫投掷杀人有自定义结算（VendelaKnifeHandler 会清冷却），其余人按原版飞刀进冷却
                if (killer != null && !isVendela(killer)) {
                    Integer ticks = GameConstants.ITEM_COOLDOWNS.get(TMMItems.KNIFE);
                    killer.getCooldowns().addCooldown(ModItems.VENDELA_KNIFE, ticks == null ? 600 : ticks);
                }
                TimeGap.LOGGER.info("[knife] kill hit, remove. target={}", serverPlayer.getName().getString());
                this.remove(RemovalReason.KILLED);
            }
        }
    }

    private static void playImpactSound(ServerLevel level, Vec3 hit, ServerPlayer source) {
        // 首参是排除的播放者，SRE 同时用它判断私有音频。无主飞刀以被击中者为声源。
        var sound = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.CHAIN_HIT);
        long seed = level.getRandom().nextLong();
        level.playSeededSound(source, hit.x, hit.y, hit.z, sound, SoundSource.PLAYERS, 1.0F, 1.0F, seed);

        // 命中由服务端判定，声源的客户端没有预播。只给范围内被排除的本人补一份。
        double range = SoundEvents.CHAIN_HIT.getRange(1.0F);
        if (source.serverLevel() == level && source.distanceToSqr(hit) < range * range) {
            source.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS,
                    hit.x, hit.y, hit.z, 1.0F, 1.0F, seed));
        }
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return Items.BEEF.getDefaultInstance();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        if (ownerUuid != null) {
            compoundTag.putUUID("OwnerUuid", ownerUuid);
        }
        compoundTag.putInt("BounceCount", this.bounceCount);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        if (compoundTag.hasUUID("OwnerUuid")) {
            ownerUuid = compoundTag.getUUID("OwnerUuid");
        }
        this.bounceCount = compoundTag.getInt("BounceCount");
    }

    private static boolean isVendela(ServerPlayer player) {
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        return gameWorld != null && gameWorld.isRole(player, VendelaRole.VENDELA);
    }
}

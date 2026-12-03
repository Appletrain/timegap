package org.agmas.timegap.cca;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import io.wifi.starrailexpress.api.RoleComponent;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

/**
 * 刺玫被动「过往」状态。
 * 60 秒一轮：锚定一个存活非杀手玩家在那刻的固定坐标；
 * 刺玫靠近锚点 15 格内生成目标投影，打投影伤害折射给本体；
 * 轮末必重新锚定（折射与否都不影响周期）。
 * 不持久化、不同步——断线重连视为无锚点，本轮作废。
 */
public class AnchorReflectComponent implements RoleComponent, ServerTickingComponent {
    public static final int ROUND_TICKS = 1200; // 60 秒
    public static final double TRIGGER_DISTANCE = 15.0;

    private final Player player;
    private UUID targetUuid;
    private double ax, ay, az;
    private int ticksLeft;
    private boolean projectorSpawned;
    private int projectorEntityId = -1;

    public AnchorReflectComponent(Player player) {
        this.player = player;
    }

    public boolean hasAnchor() {
        return targetUuid != null;
    }

    public UUID getTargetUuid() {
        return targetUuid;
    }

    public double getAx() { return ax; }
    public double getAy() { return ay; }
    public double getAz() { return az; }

    /** 设置新锚点，重置本轮计时 */
    public void setAnchor(UUID target, double x, double y, double z) {
        this.targetUuid = target;
        this.ax = x;
        this.ay = y;
        this.az = z;
        this.ticksLeft = ROUND_TICKS;
        this.projectorSpawned = false;
        this.projectorEntityId = -1;
    }

    /** 计时推进，返回剩余 tick */
    public int tickDown() {
        return --ticksLeft;
    }

    public boolean isExpired() {
        return ticksLeft <= 0;
    }

    public boolean isProjectorSpawned() {
        return projectorSpawned;
    }

    public void markProjectorSpawned(int entityId) {
        this.projectorSpawned = true;
        this.projectorEntityId = entityId;
    }

    public int getProjectorEntityId() {
        return projectorEntityId;
    }

    public void clearAnchor() {
        targetUuid = null;
        ticksLeft = 0;
        projectorSpawned = false;
        projectorEntityId = -1;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    /** 局外归零：组件从存档读回来，上一局的锚点与倒计时会残留到下一局 */
    @Override
    public void serverTick() {
        if (player.level().isClientSide()) return;
        if (!(player instanceof ServerPlayer sp)) return;
        SREGameWorldComponent world = SREGameWorldComponent.getInstance(sp);
        if (world != null && !world.isRunning() && hasAnchor()) {
            clearAnchor();
        }
    }

    @Override
    public void init() {
        clearAnchor();
    }

    @Override
    public void clear() {
        clearAnchor();
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
    }
}

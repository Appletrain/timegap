package org.agmas.timegap.cca;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.timegap.TimeGap;
import io.wifi.starrailexpress.api.RoleComponent;

/**
 * 时隙组件：环形缓冲记录最近 100 tick（5 秒）的位置历史。
 * 历史不持久化、不同步——断线重连视为无历史。
 */
public class TimeSlotComponent implements RoleComponent, org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent {
    public static final int HISTORY_LENGTH = 100;

    private final Player player;
    private final ResourceKey<Level>[] dims = new ResourceKey[HISTORY_LENGTH];
    private final double[] xs = new double[HISTORY_LENGTH];
    private final double[] ys = new double[HISTORY_LENGTH];
    private final double[] zs = new double[HISTORY_LENGTH];
    private final float[] yaws = new float[HISTORY_LENGTH];
    private final float[] pitchs = new float[HISTORY_LENGTH];
    private int head = 0;
    private boolean filled = false;
    private boolean clockBought = false;

    public TimeSlotComponent(Player player) {
        this.player = player;
    }

    /** 每 tick 记录当前位置（由 CCA 自动调用） */
    @Override
    public void serverTick() {
        if (player.level().isClientSide()) return;
        if (player.isRemoved() || !player.isAlive()) return;
        recordPosition(player.level().dimension(), player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
    }

    void recordPosition(ResourceKey<Level> dimension, double x, double y, double z, float yaw, float pitch) {
        dims[head] = dimension;
        xs[head] = x;
        ys[head] = y;
        zs[head] = z;
        yaws[head] = yaw;
        pitchs[head] = pitch;
        head = (head + 1) % HISTORY_LENGTH;
        if (head == 0) filled = true;
    }

    /** 读取 5 秒前的位置；历史不足 5 秒时回到最早记录 */
    public Snapshot getSnapshot5s() {
        if (!filled && head == 0) return null;
        int idx = filled ? head : 0;
        if (dims[idx] == null) return null;
        return new Snapshot(dims[idx], xs[idx], ys[idx], zs[idx], yaws[idx], pitchs[idx]);
    }

    /** 执行回溯：仅限同维度。成功返回 true */
    public boolean rewind() {
        Snapshot s = getSnapshot5s();
        if (s == null) return false;
        if (!(player instanceof ServerPlayer sp)) return false;
        if (!sp.level().dimension().equals(s.dim())) return false;
        sp.teleportTo(sp.serverLevel(), s.x(), s.y(), s.z(), s.yaw(), s.pitch());
        return true;
    }

    @Override public Player getPlayer() { return player; }
    @Override public void init() { head = 0; filled = false; clockBought = false; }
    @Override public void clear() { init(); }
    public boolean isClockBought() { return clockBought; }
    public void setClockBought(boolean v) { clockBought = v; }
    @Override public void writeToSyncNbt(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { }
    @Override public void readFromSyncNbt(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { }

    public record Snapshot(ResourceKey<Level> dim, double x, double y, double z, float yaw, float pitch) { }
}

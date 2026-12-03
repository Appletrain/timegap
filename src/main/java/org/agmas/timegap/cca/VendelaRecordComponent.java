package org.agmas.timegap.cca;

import io.wifi.starrailexpress.api.RoleComponent;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 刺玫的位置记录。
 * 锚点购买时写入，沙漏使用时读出，用于生成投影与回溯。
 */
public class VendelaRecordComponent implements RoleComponent, ServerTickingComponent {

    /** 记录半径（格） */
    public static final double RECORD_RADIUS = 10.0;

    public record Snapshot(UUID uuid, double x, double y, double z, float yaw, float pitch) {
    }

    private final Player player;
    private final List<Snapshot> snapshots = new ArrayList<>();
    private boolean hourglassUsed = false;

    public VendelaRecordComponent(Player player) {
        this.player = player;
    }

    /** 以自己为中心记录周围玩家（含自己），返回记录到的数量 */
    public int record() {
        snapshots.clear();
        if (!(player instanceof ServerPlayer sp)) {
            return 0;
        }
        List<Player> found = sp.serverLevel().getEntitiesOfClass(Player.class,
                sp.getBoundingBox().inflate(RECORD_RADIUS),
                p -> !p.isSpectator() && p.position().distanceTo(sp.position()) <= RECORD_RADIUS);
        for (Player p : found) {
            snapshots.add(new Snapshot(p.getUUID(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
        }
        boolean selfIn = false;
        for (Snapshot s : snapshots) {
            if (s.uuid().equals(sp.getUUID())) {
                selfIn = true;
                break;
            }
        }
        if (!selfIn) {
            snapshots.add(new Snapshot(sp.getUUID(), sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), sp.getXRot()));
        }
        sync();
        return snapshots.size();
    }

    public List<Snapshot> getSnapshots() {
        return snapshots;
    }

    public boolean hasRecord() {
        return !snapshots.isEmpty();
    }

    /** 本局是否已使用过时之沙 */
    public boolean isHourglassUsed() {
        return hourglassUsed;
    }

    public void setHourglassUsed(boolean v) {
        this.hourglassUsed = v;
    }

    public void sync() {
        TimeGapComponents.VENDELA_RECORD_KEY.sync(this.player);
    }

    @Override
    public void serverTick() {
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        snapshots.clear();
        hourglassUsed = false;
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
    }

    @Override
    public void readFromNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        ListTag list = new ListTag();
        for (Snapshot s : snapshots) {
            CompoundTag t = new CompoundTag();
            t.putUUID("U", s.uuid());
            t.putDouble("X", s.x());
            t.putDouble("Y", s.y());
            t.putDouble("Z", s.z());
            t.putFloat("Yaw", s.yaw());
            t.putFloat("Pitch", s.pitch());
            list.add(t);
        }
        tag.put("Snapshots", list);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        snapshots.clear();
        if (!tag.contains("Snapshots")) {
            return;
        }
        ListTag list = tag.getList("Snapshots", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            snapshots.add(new Snapshot(
                    t.hasUUID("U") ? t.getUUID("U") : new UUID(0L, 0L),
                    t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"),
                    t.getFloat("Yaw"), t.getFloat("Pitch")));
        }
    }
}

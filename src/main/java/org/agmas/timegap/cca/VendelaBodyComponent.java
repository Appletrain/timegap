package org.agmas.timegap.cca;

import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.UUID;

/**
 * 挂在尸体上的标记组件。
 * 只记录「谁用飞刀杀的、什么时候能摸、有没有摸过」，不改动尸体任何原生行为。
 */
public class VendelaBodyComponent implements RoleComponent, ServerTickingComponent {

    /** 击杀后多久尸体开始发光并能回收 */
    public static final int READY_DELAY_TICKS = 15 * 20;

    private final PlayerBodyEntity body;

    private UUID killerUuid = null;
    private long readyAt = 0L;
    private boolean ready = false;
    private boolean looted = false;

    public VendelaBodyComponent(PlayerBodyEntity body) {
        this.body = body;
    }

    /** 记录一次「被刺玫用飞刀击杀」 */
    public void markKilledBy(UUID killer) {
        this.killerUuid = killer;
        this.readyAt = this.body.level().getGameTime() + READY_DELAY_TICKS;
        this.ready = false;
        this.looted = false;
        sync();
    }

    public UUID getKillerUuid() {
        return killerUuid;
    }

    /** 该玩家此刻是否应该看到这具尸体发光 */
    public boolean isGlowingFor(UUID playerUuid) {
        return killerUuid != null && killerUuid.equals(playerUuid) && ready && !looted;
    }

    /** 尝试回收一次，成功返回 true */
    public boolean tryLoot() {
        if (!ready || looted) {
            return false;
        }
        looted = true;
        sync();
        return true;
    }

    public void sync() {
        TimeGapComponents.VENDELA_BODY_KEY.sync(this.body);
    }

    @Override
    public void serverTick() {
        if (ready || killerUuid == null) {
            return;
        }
        if (this.body.level().isClientSide()) {
            return;
        }
        if (this.body.level().getGameTime() >= readyAt) {
            ready = true;
            sync();
        }
    }

    @Override
    public Player getPlayer() {
        return null;
    }

    @Override
    public void init() {
    }

    @Override
    public void clear() {
        killerUuid = null;
        readyAt = 0L;
        ready = false;
        looted = false;
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer player) {
        return killerUuid != null && killerUuid.equals(player.getUUID());
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
    }

    @Override
    public void readFromNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        if (killerUuid != null) {
            tag.putUUID("Killer", killerUuid);
        }
        tag.putBoolean("Ready", ready);
        tag.putBoolean("Looted", looted);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        this.killerUuid = tag.hasUUID("Killer") ? tag.getUUID("Killer") : null;
        this.ready = tag.getBoolean("Ready");
        this.looted = tag.getBoolean("Looted");
    }
}

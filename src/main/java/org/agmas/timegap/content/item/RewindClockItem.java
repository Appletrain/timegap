package org.agmas.timegap.content.item;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeath;
import io.wifi.starrailexpress.event.ShouldDropOnDeath;
import io.wifi.starrailexpress.event.OnDeathWithBody;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.agmas.timegap.TimeGap;
import org.agmas.timegap.cca.VendelaRecordComponent;
import org.agmas.timegap.logic.VendelaProjectionHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 倒走表：
 * 右键记录自身五格内所有玩家坐标（含自己），进入激活态持续 10 秒；
 * 期间持有者再次右键（手动）或死亡（自动）触发回档：
 * 所有被记录玩家回到记录位置（死亡者复活），
 * 持有者变成失忆患者（清空物品栏）。
 * 倒走表一次性：仅触发回档时消耗；10 秒窗口结束未回档则表保留，可再次使用。
 */
public class RewindClockItem extends Item {

    private static final Logger LOGGER = LoggerFactory.getLogger("TimeGap-RewindClock");
    public static final double RECORD_RADIUS = 5.0;
    public static final int ACTIVE_TICKS = 200; // 10 秒

    private static final String TAG_ACTIVE = "tg_active";
    private static final String TAG_EXPIRE = "tg_expire";
    private static final String TAG_RECORDS = "tg_records";

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.timegap.clock.desc1"));
        tooltip.add(Component.translatable("tooltip.timegap.clock.desc2"));
        var cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd != null && cd.copyTag().getInt(TAG_ACTIVE) == 1) {
            tooltip.add(Component.translatable("tooltip.timegap.clock.active"));
        }
    }

    public RewindClockItem(Properties properties) {
        super(properties);
    }

    public static boolean isActive(ItemStack stack, Level level) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return false;
        CompoundTag tag = data.copyTag();
        if (tag.getByte(TAG_ACTIVE) != 1) return false;
        if (level == null) return false;
        return level.getGameTime() < tag.getLong(TAG_EXPIRE);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
            if (isActive(stack, level)) {
                trigger(sp, stack);
            } else {
                record(sp, stack, serverLevel);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private static void record(ServerPlayer sp, ItemStack stack, ServerLevel level) {
        List<VendelaRecordComponent.Snapshot> found = new ArrayList<>();
        List<Player> players = level.getEntitiesOfClass(Player.class,
                sp.getBoundingBox().inflate(RECORD_RADIUS),
                p -> !p.isSpectator() && p.position().distanceTo(sp.position()) <= RECORD_RADIUS);
        for (Player p : players) {
            found.add(new VendelaRecordComponent.Snapshot(p.getUUID(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
        }
        boolean selfIn = false;
        for (VendelaRecordComponent.Snapshot s : found) {
            if (s.uuid().equals(sp.getUUID())) {
                selfIn = true;
                break;
            }
        }
        if (!selfIn) {
            found.add(new VendelaRecordComponent.Snapshot(sp.getUUID(), sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), sp.getXRot()));
        }
        CompoundTag root = new CompoundTag();
        root.putByte(TAG_ACTIVE, (byte) 1);
        root.putLong(TAG_EXPIRE, level.getGameTime() + ACTIVE_TICKS);
        ListTag list = new ListTag();
        for (VendelaRecordComponent.Snapshot s : found) {
            CompoundTag t = new CompoundTag();
            t.putUUID("U", s.uuid());
            t.putDouble("X", s.x());
            t.putDouble("Y", s.y());
            t.putDouble("Z", s.z());
            t.putFloat("Yaw", s.yaw());
            t.putFloat("Pitch", s.pitch());
            list.add(t);
        }
        root.put(TAG_RECORDS, list);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        sp.getInventory().setChanged();
        sp.displayClientMessage(Component.translatable("message.timegap.clock.recorded", found.size()), true);
        LOGGER.info("RewindClock activated: {} players recorded by {}", found.size(), sp.getName().getString());
    }

    /** 触发回档：被记录玩家回到记录位置（死亡者复活），持有者变失忆患者 */
    private static void trigger(ServerPlayer holder, ItemStack clock) {
        CustomData data = clock.get(DataComponents.CUSTOM_DATA);
        if (data == null) return;
        ServerLevel level = holder.serverLevel();
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null || !game.isRunning()) return;
        CompoundTag tag = data.copyTag();
        List<VendelaRecordComponent.Snapshot> snapshots = readSnapshots(tag);
        if (snapshots.isEmpty()) return;
        int rewound = 0;
        for (VendelaRecordComponent.Snapshot s : snapshots) {
            ServerPlayer target = level.getServer().getPlayerList().getPlayer(s.uuid());
            if (target == null) continue;
            if (!GameUtils.isPlayerAliveAndSurvival(target)) {
                GameUtils.revivePlayer(target, s.x(), s.y(), s.z());
                rewound++;
            } else {
                target.teleportTo(level, s.x(), s.y(), s.z(), s.yaw(), s.pitch());
                rewound++;
            }
        }
        clock.shrink(1);
        holder.getInventory().setChanged();
        holder.displayClientMessage(Component.translatable("message.timegap.clock.rewound"), true);
        VendelaProjectionHandler.becomeAmnesiac(holder);
        LOGGER.info("RewindClock triggered by {}: {} players rewound", holder.getName().getString(), rewound);
    }

    private static List<VendelaRecordComponent.Snapshot> readSnapshots(CompoundTag tag) {
        List<VendelaRecordComponent.Snapshot> out = new ArrayList<>();
        if (!tag.contains(TAG_RECORDS)) return out;
        ListTag list = tag.getList(TAG_RECORDS, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            out.add(new VendelaRecordComponent.Snapshot(
                    t.hasUUID("U") ? t.getUUID("U") : new UUID(0L, 0L),
                    t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"),
                    t.getFloat("Yaw"), t.getFloat("Pitch")));
        }
        return out;
    }

    /** 持有者死亡时（护盾后）触发回档并取消死亡。返回 false 取消死亡 */
    public static boolean onHolderDeath(Player victim, ResourceLocation reason) {
        if (!(victim instanceof ServerPlayer sp)) return true;
        var inv = sp.getInventory();
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            ItemStack stack = inv.getItem(slot);
            if (!stack.isEmpty() && stack.getItem() instanceof RewindClockItem && isActive(stack, sp.level())) {
                trigger(sp, stack);
                return false;
            }
        }
        return true;
    }

    public static void init() {
        AfterShieldAllowPlayerDeath.EVENT.register(RewindClockItem::onHolderDeath);
        // 死亡掉落白名单：SRE 默认只掉左轮等特定物品，倒走表需显式声明可掉落
        ShouldDropOnDeath.EVENT.register(stack -> stack.getItem() instanceof RewindClockItem);
        // SRE 死亡流程先复制背包进尸体容器、后才执行掉落置空，
        // 可掉落物品会在尸体容器里残留一份，这里从尸体中删除
        OnDeathWithBody.EVENT.register((player, killer, roleId, body) -> {
            var items = body.getComponent().getCorpseInventory().getItems();
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).getItem() instanceof RewindClockItem) {
                    items.set(i, ItemStack.EMPTY);
                }
            }
        });
        AfterShieldAllowPlayerDeathWithKiller.EVENT.register((victim, killer, reason) -> onHolderDeath(victim, reason));
        LOGGER.info("RewindClock registered");
    }
}

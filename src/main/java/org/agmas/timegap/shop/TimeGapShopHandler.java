package org.agmas.timegap.shop;

import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.KillerKnifeDurability;
import io.wifi.starrailexpress.game.KillerKnifeShopEntry;
import io.wifi.starrailexpress.game.ShopContent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.timegap.cca.TimeGapComponents;
import org.agmas.timegap.cca.VendelaRecordComponent;
import org.agmas.timegap.game.roles.killer.VendelaRole;
import org.agmas.timegap.cca.TimeSlotComponent;
import org.agmas.timegap.game.roles.innocence.TimeSlotRole;
import org.agmas.timegap.init.ModItems;
import org.agmas.timegap.init.ModSounds;
import org.agmas.timegap.logic.VendelaProjectionHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 刺玫商店。
 * 注意：ShopContent.customEntries 是全量替换，注册后角色不再使用默认杀手商店。
 * 信标（锚点）与时之沙（沙漏）只作为图标，购买后不发放物品实体。
 */
public class TimeGapShopHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("TimeGap-Shop");

    public static List<ShopEntry> getVendelaEntries() {
        List<ShopEntry> entries = new ArrayList<>();

        // 刀 105 —— 保留首购半价与耐久替换语义
        entries.add(new KillerKnifeShopEntry(TMMItems.KNIFE.getDefaultInstance(), 105) {
            @Override
            public boolean canBuy(Player player) {
                final var inventory = player.getInventory();
                for (int i = 0; i < inventory.getContainerSize(); i++) {
                    final ItemStack stack = inventory.getItem(i);
                    if (stack.isEmpty() || !stack.is(TMMItems.KNIFE)) {
                        continue;
                    }
                    // 只拦还能用的刀；耐久耗尽的刀放行，交给 onBuy 原地刷新
                    if (!KillerKnifeDurability.isDepleted(stack)) {
                        return false;
                    }
                }
                return super.canBuy(player);
            }
        });

        // 撬锁器 80 —— 与原版 SREConfig.lockpickPrice 默认值一致（该项目价格一律硬编码，避免引入 Cloth Config 编译依赖）
        entries.add(new ShopEntry(
                TMMItems.LOCKPICK.getDefaultInstance(),
                80,
                ShopEntry.Type.TOOL
        ));

        // 飞刀 150 —— 刺玫专属飞刀，独立物品与实体
        entries.add(new ShopEntry(
                ModItems.VENDELA_KNIFE.getDefaultInstance(),
                150,
                ShopEntry.Type.WEAPON
        ));

        // 关灯 100 —— 必须覆写 onBuy，否则只是给个死物
        entries.add(new ShopEntry(TMMItems.BLACKOUT.getDefaultInstance(), 100, ShopEntry.Type.TOOL) {
            @Override
            public boolean onBuy(Player player) {
                return SREPlayerShopComponent.useBlackout(player);
            }
        });

        // 疯魔 500 —— 冷却中不可买，购买即进入疯魔状态
        entries.add(new ShopEntry(TMMItems.PSYCHO_MODE.getDefaultInstance(), 500, ShopEntry.Type.WEAPON) {
            @Override
            public boolean canBuy(Player player) {
                if (player.getCooldowns().isOnCooldown(TMMItems.PSYCHO_MODE)) {
                    return false;
                }
                return super.canBuy(player);
            }

            @Override
            public boolean onBuy(Player player) {
                if (player.getCooldowns().isOnCooldown(TMMItems.PSYCHO_MODE)) {
                    return false;
                }
                return SREPlayerShopComponent.usePsychoMode(player);
            }
        });

        // 信标 100 —— 购买即记录位置并播音效，不给物品；每局只能买一次
        entries.add(new ShopEntry(ModItems.ANCHOR.getDefaultInstance(), 100, ShopEntry.Type.TOOL) {
            @Override
            public boolean canBuy(Player player) {
                VendelaRecordComponent comp = TimeGapComponents.getRecord(player);
                if (comp != null && comp.hasRecord()) {
                    setFailedMessage(Component.translatable("message.timegap.vendela.alreadyset"));
                    return false;
                }
                return super.canBuy(player);
            }

            @Override
            public boolean onBuy(Player player) {
                VendelaRecordComponent comp = TimeGapComponents.getRecord(player);
                if (comp == null) {
                    return false;
                }
                int count = comp.record();
                if (player instanceof ServerPlayer sp) {
                    sp.serverLevel().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                            ModSounds.ANCHOR_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.0f);
                    sp.displayClientMessage(Component.translatable("message.timegap.vendela.recorded", count), true);
                }
                LOGGER.info("Recorded {} positions for {}", count, player.getName().getString());
                return true;
            }
        });

        // 时之沙 400 —— 购买即生成投影；无记录、或本局已用过则拒绝购买
        entries.add(new ShopEntry(ModItems.HOURGLASS.getDefaultInstance(), 400, ShopEntry.Type.TOOL) {
            @Override
            public boolean canBuy(Player player) {
                VendelaRecordComponent comp = TimeGapComponents.getRecord(player);
                if (comp == null || !comp.hasRecord()) {
                    setFailedMessage(Component.translatable("message.timegap.vendela.norecord"));
                    return false;
                }
                // 门禁：每局只能用一次，靠本组件自己的标记锁住。
                // 不要依赖别的机制顺手挡——那层一改，这里就会漏成无限连买，
                // 而第二次买会提前处决上一轮的受害者。
                if (comp.isHourglassUsed()) {
                    setFailedMessage(Component.translatable("message.timegap.vendela.hourglassused"));
                    return false;
                }
                return super.canBuy(player);
            }

            @Override
            public boolean onBuy(Player player) {
                VendelaRecordComponent comp = TimeGapComponents.getRecord(player);
                if (!(player instanceof ServerPlayer sp) || comp == null || !comp.hasRecord()) {
                    return false;
                }
                // 先回溯到自己的记录点，再生成投影
                for (VendelaRecordComponent.Snapshot snap : comp.getSnapshots()) {
                    if (snap.uuid().equals(sp.getUUID())) {
                        sp.teleportTo(sp.serverLevel(), snap.x(), snap.y(), snap.z(), snap.yaw(), snap.pitch());
                        break;
                    }
                }
                int count = VendelaProjectionHandler.start(sp, comp.getSnapshots());
                if (count <= 0) {
                    sp.displayClientMessage(Component.translatable("message.timegap.vendela.norecord"), true);
                    return false;
                }
                comp.setHourglassUsed(true);
                comp.sync();
                sp.displayClientMessage(Component.translatable("message.timegap.vendela.recorded", count), true);
                return true;
            }
        });

        return entries;
    }

    /** 时隙商店：倒走表 500 金币，每局限购一次，购买后发放物品实体 */
    public static List<ShopEntry> getTimeslotEntries() {
        List<ShopEntry> entries = new ArrayList<>();
        entries.add(new ShopEntry(ModItems.REWIND_CLOCK.getDefaultInstance(), 500, ShopEntry.Type.TOOL) {
            @Override
            public boolean canBuy(Player player) {
                TimeSlotComponent comp = TimeGapComponents.getTimeSlot(player);
                if (comp != null && comp.isClockBought()) {
                    setFailedMessage(Component.translatable("message.timegap.timeslot.clockbought"));
                    return false;
                }
                return super.canBuy(player);
            }

            @Override
            public boolean onBuy(Player player) {
                TimeSlotComponent comp = TimeGapComponents.getTimeSlot(player);
                if (comp == null || comp.isClockBought()) {
                    return false;
                }
                boolean ok = super.onBuy(player);
                if (ok) {
                    comp.setClockBought(true);
                }
                return ok;
            }
        });
        return entries;
    }

    public static void init() {
        ShopContent.customEntries.put(VendelaRole.VENDELA_ID, getVendelaEntries());
        ShopContent.customEntries.put(TimeSlotRole.TIME_SLOT_ID, getTimeslotEntries());
        LOGGER.info("Shop entries registered for {}", VendelaRole.VENDELA_ID);
    }
}

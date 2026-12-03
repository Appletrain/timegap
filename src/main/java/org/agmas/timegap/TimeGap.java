package org.agmas.timegap;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import io.wifi.starrailexpress.rules.DropRules;
import net.minecraft.resources.ResourceLocation;
import org.agmas.timegap.content.item.RewindClockItem;
import org.agmas.timegap.net.AnchorAmbientPayload;
import org.agmas.timegap.net.VendelaKnifeThrowReceiver;
import org.agmas.timegap.init.ModEntities;
import org.agmas.timegap.init.ModItems;
import org.agmas.timegap.init.ModRoles;
import org.agmas.timegap.init.ModSounds;
import org.agmas.timegap.logic.AnchorReflectHandler;
import org.agmas.timegap.logic.TimeSlotAbilityHandler;
import org.agmas.timegap.logic.VendelaKnifeHandler;
import org.agmas.timegap.logic.VendelaProjectionHandler;
import org.agmas.timegap.shop.TimeGapShopHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TimeGap implements ModInitializer {
    public static final String MOD_ID = "timegap";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Loading TimeGap...");
        PayloadTypeRegistry.playS2C().register(AnchorAmbientPayload.TYPE, AnchorAmbientPayload.CODEC);
        ModItems.init();
        // 悬念刀要能用 Q 投掷：SRE 的 KeyBindingMixin 在 consumeClick 层就吞掉 Q，
        // 只有进了 DropRules 白名单才放行到 LocalPlayer.drop（我们的 VendelaKnifeDropMixin 拦在那里）。
        // SRE 自身只在这个列表里登记原版飞刀，属于静态白名单、初始化期一次性填充、运行期不 clear。
        DropRules.canDropItem.add("timegap:vendela_knife");
        ModEntities.init();
        VendelaKnifeThrowReceiver.init();
        TimeGapShopHandler.init();  // 商店条目注册：商店 UI 在客户端本地读 customEntries，必须双端注册
        ModSounds.init();
        ModRoles.init();
        TimeSlotAbilityHandler.init();
        VendelaKnifeHandler.init();
        VendelaProjectionHandler.init();
        AnchorReflectHandler.init();
        RewindClockItem.init();

        LOGGER.info("TimeGap loaded successfully!");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}

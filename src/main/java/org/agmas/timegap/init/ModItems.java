package org.agmas.timegap.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.agmas.timegap.TimeGap;
import org.agmas.timegap.content.item.AnchorItem;
import org.agmas.timegap.content.item.HourglassItem;
import org.agmas.timegap.content.item.RewindClockItem;
import org.agmas.timegap.content.item.VendelaKnifeItem;

public class ModItems {
    public static final AnchorItem ANCHOR = new AnchorItem(new Item.Properties().stacksTo(1));
    public static final HourglassItem HOURGLASS = new HourglassItem(new Item.Properties().stacksTo(1));
    public static final RewindClockItem REWIND_CLOCK = new RewindClockItem(new Item.Properties().stacksTo(1));
    /** 刺玫专属飞刀：独立物品与实体，渲染可换模型 */
    public static final VendelaKnifeItem VENDELA_KNIFE = new VendelaKnifeItem(new Item.Properties().stacksTo(16));

    public static void init() {
        Registry.register(BuiltInRegistries.ITEM, TimeGap.id("anchor"), ANCHOR);
        Registry.register(BuiltInRegistries.ITEM, TimeGap.id("hourglass"), HOURGLASS);
        Registry.register(BuiltInRegistries.ITEM, TimeGap.id("rewind_clock"), REWIND_CLOCK);
        Registry.register(BuiltInRegistries.ITEM, TimeGap.id("vendela_knife"), VENDELA_KNIFE);
    }
}

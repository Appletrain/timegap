package org.agmas.timegap.content.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * 信标 - 只负责记录位置
 * 购买即记录以使用者为中心十格内所有玩家的坐标，不发放物品实体
 */
public class AnchorItem extends Item {
    public AnchorItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.timegap.anchor.desc1"));
        tooltip.add(Component.translatable("tooltip.timegap.anchor.desc2"));
    }
}

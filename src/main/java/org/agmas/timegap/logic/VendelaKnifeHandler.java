package org.agmas.timegap.logic;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.combat.ItemCooldownModifierApi;
import io.wifi.starrailexpress.contract.combat.WeaponCombatEvents;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.event.OnDeathWithBody;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.content.entity.PuppeteerBodyEntity;
import org.agmas.timegap.TimeGap;
import org.agmas.timegap.cca.TimeGapComponents;
import org.agmas.timegap.cca.VendelaBodyComponent;
import org.agmas.timegap.game.roles.killer.VendelaRole;
import org.agmas.timegap.init.ModItems;

/**
 * 刺玫用飞刀击杀后：
 * 1. 清掉本飞刀冷却
 * 2. 给尸体挂上标记，15 秒后开始发光并允许回收
 * 判据认三种：本飞刀物品 id、timegap:vendela_knife_hit 兜底、原版 noellesroles:throwing_knife_hit（兼容旧刀）。
 */
public class VendelaKnifeHandler {

    public static void init() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() || !(player instanceof ServerPlayer sp) || !(entity instanceof PlayerBodyEntity body)) {
                return InteractionResult.PASS;
            }
            VendelaBodyComponent comp = TimeGapComponents.getVendelaBody(body);
            if (comp == null || !comp.isGlowingFor(sp.getUUID()) || !VendelaCheck.isVendela(sp)) {
                return InteractionResult.PASS;
            }
            if (!comp.tryLoot()) {
                return InteractionResult.PASS;
            }
            ItemStack knife = ModItems.VENDELA_KNIFE.getDefaultInstance();
            if (!sp.getInventory().add(knife)) {
                sp.drop(knife, false);
            }
            sp.displayClientMessage(Component.translatable("message.timegap.vendela.looted"), true);
            return InteractionResult.SUCCESS;
        });

        ItemCooldownModifierApi.KNIFE_COOLDOWN_TARGET.register((player, weapon, current) ->
                weapon.is(ModItems.VENDELA_KNIFE) ? ModItems.VENDELA_KNIFE : current);

        WeaponCombatEvents.BEFORE_MELEE_COMBAT.register(WeaponCombatEvents.PHASE_SECURITY_GUARD, (ctx, current) -> {
            if (ctx.actionKind() == WeaponCombatEvents.MeleeActionKind.KNIFE_STAB
                    && ctx.weaponStack().is(ModItems.VENDELA_KNIFE)
                    && ctx.target() instanceof PuppeteerBodyEntity body
                    && !body.isRemoved()
                    && body.distanceTo(ctx.attacker()) <= 4.25
                    && ctx.attacker().hasLineOfSight(body)
                    && !ctx.attacker().isCreative()) {
                ctx.attacker().getCooldowns().addCooldown(ModItems.VENDELA_KNIFE, ctx.baseCooldownTicks());
            }
            return current;
        });

        OnDeathWithBody.EVENT.register((victim, killer, deathReason, body) -> {
            if (killer == null || body == null || deathReason == null) {
                return;
            }
            ResourceLocation knifeId = BuiltInRegistries.ITEM.getKey(ModItems.VENDELA_KNIFE);
            ResourceLocation selfHit = TimeGap.id("vendela_knife_hit");
            ResourceLocation legacyHit = ResourceLocation.fromNamespaceAndPath("noellesroles", "throwing_knife_hit");
            if (!deathReason.equals(knifeId) && !deathReason.equals(selfHit) && !deathReason.equals(legacyHit)) {
                return;
            }
            SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(killer.level());
            if (gameWorld == null || !gameWorld.isRole(killer, VendelaRole.VENDELA)) {
                return;
            }
            killer.getCooldowns().removeCooldown(ModItems.VENDELA_KNIFE);
            killer.getCooldowns().removeCooldown(org.agmas.noellesroles.init.ModItems.THROWING_KNIFE);

            VendelaBodyComponent comp = TimeGapComponents.getVendelaBody(body);
            if (comp != null) {
                comp.markKilledBy(killer.getUUID());
            }
        });
    }
}

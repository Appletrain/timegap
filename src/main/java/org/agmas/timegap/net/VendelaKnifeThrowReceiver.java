package org.agmas.timegap.net;

import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.timegap.content.entity.VendelaKnifeEntity;
import org.agmas.timegap.init.ModEntities;
import org.agmas.timegap.init.ModItems;

/**
 * 刺玫飞刀投掷处理。门禁与原版 TryThrowItemPacket 接收器一致（旁观者、SAFE_TIME 效果），
 * 冷却用本飞刀自己的物品，与原版刀完全隔离。
 */
public class VendelaKnifeThrowReceiver {

    public static final int COOLDOWN_TICKS = 20;

    public static void init() {
        PayloadTypeRegistry.playC2S().register(ThrowVendelaKnifePayload.TYPE, ThrowVendelaKnifePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ThrowVendelaKnifePayload.TYPE,
                (payload, context) -> context.server().execute(() -> handle(context.player())));
    }

    private static void handle(ServerPlayer player) {
        if (player.isSpectator()) {
            return;
        }
        if (player.hasEffect(ModEffects.SAFE_TIME)) {
            return;
        }
        if (GameUtils.isPlayerAliveAndSurvival(player)
                && player.getCooldowns().isOnCooldown(ModItems.VENDELA_KNIFE)) {
            return;
        }
        if (!player.getMainHandItem().is(ModItems.VENDELA_KNIFE)) {
            return;
        }
        if (!player.isCreative()) {
            player.getMainHandItem().shrink(1);
        }
        VendelaKnifeEntity knife = new VendelaKnifeEntity(ModEntities.VENDELA_KNIFE, player, player.level(),
                ModItems.VENDELA_KNIFE.getDefaultInstance());
        knife.setPos(player.getEyePosition());
        knife.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 2.0f, 0.0f);
        knife.setOwner(player);
        player.level().addFreshEntity(knife);
        player.swing(InteractionHand.MAIN_HAND, true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
    }
}

package org.agmas.timegap;

import java.util.HashMap;
import java.util.Map;

import io.wifi.starrailexpress.api.registry.ClientRoleController;
import io.wifi.starrailexpress.api.registry.RoleClientBootstrap;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.timegap.cca.TimeGapComponents;
import org.agmas.timegap.cca.VendelaBodyComponent;
import org.agmas.timegap.client.renderer.VendelaKnifeRenderer;
import org.agmas.timegap.content.item.RewindClockItem;
import org.agmas.timegap.game.roles.killer.VendelaRole;
import org.agmas.timegap.init.ModEntities;
import org.agmas.timegap.init.ModItems;
import org.agmas.timegap.init.ModSounds;
import org.agmas.timegap.net.AnchorAmbientPayload;
import org.agmas.timegap.net.ThrowVendelaKnifePayload;

public class TimeGapClient implements RoleClientBootstrap {

    private static final int TIMEGAP_VENDELA_OUTLINE_COLOR = 0x9C3A5A;
    private static final Map<Integer, AmbientLoopSound> AMBIENT_LOOPS = new HashMap<>();

    @Override
    public void register(Context context) {
        ItemProperties.register(ModItems.REWIND_CLOCK, TimeGap.id("active"),
                (stack, level, entity, seed) -> RewindClockItem.isActive(stack, level) ? 1.0F : 0.0F);

        EntityRendererRegistry.register(ModEntities.VENDELA_KNIFE, VendelaKnifeRenderer::new);

        ClientPlayNetworking.registerGlobalReceiver(AnchorAmbientPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> handleAmbient(payload)));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clearAmbientLoops(client));

        context.registerController(TimeGap.id("client_rules"), new ClientRoleController() {
            @Override
            public Boolean glow(Entity entity) {
                return shouldGlowBody(entity) ? Boolean.TRUE : null;
            }

            @Override
            public Integer outline(Entity entity) {
                return shouldGlowBody(entity) ? TIMEGAP_VENDELA_OUTLINE_COLOR : null;
            }

            @Override
            public boolean suppress(KeyMapping key, KeyAction action) {
                Minecraft client = Minecraft.getInstance();
                if (client.screen != null || client.player == null || !key.same(client.options.keyDrop)) {
                    return false;
                }
                if (!client.player.getMainHandItem().is(ModItems.VENDELA_KNIFE)) {
                    return false;
                }
                if (action != KeyAction.CLICK) {
                    return false;
                }
                ClientPlayNetworking.send(new ThrowVendelaKnifePayload());
                return true;
            }
        });
    }

    private static boolean shouldGlowBody(Entity entity) {
        if (!(entity instanceof PlayerBodyEntity body) || !entity.level().isClientSide()) {
            return false;
        }
        Player viewer = Minecraft.getInstance().player;
        if (viewer == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.getNullable(viewer.level());
        if (game == null || !game.isRole(viewer, VendelaRole.VENDELA)) {
            return false;
        }
        VendelaBodyComponent comp = TimeGapComponents.getVendelaBody(body);
        return comp != null && comp.isGlowingFor(viewer.getUUID());
    }

    private static void clearAmbientLoops(Minecraft client) {
        for (AmbientLoopSound sound : AMBIENT_LOOPS.values()) {
            client.getSoundManager().stop(sound);
        }
        AMBIENT_LOOPS.clear();
    }

    private static void handleAmbient(AnchorAmbientPayload payload) {
        Minecraft client = Minecraft.getInstance();
        AmbientLoopSound old = AMBIENT_LOOPS.remove(payload.entityId());
        if (old != null) {
            client.getSoundManager().stop(old);
        }
        if (payload.start()) {
            AmbientLoopSound sound = new AmbientLoopSound(payload.entityId(),
                    payload.x(), payload.y(), payload.z());
            AMBIENT_LOOPS.put(payload.entityId(), sound);
            client.getSoundManager().play(sound);
        }
    }

    private static class AmbientLoopSound extends AbstractTickableSoundInstance {
        private final int entityId;

        AmbientLoopSound(int entityId, double x, double y, double z) {
            super(ModSounds.ANCHOR_AMBIENT, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.entityId = entityId;
            this.looping = true;
            this.delay = 0;
            this.volume = 1.0F;
            this.pitch = 1.0F;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public void tick() {
            Minecraft client = Minecraft.getInstance();
            ClientLevel level = client.level;
            Entity ent = level == null ? null : level.getEntity(this.entityId);
            if (ent == null || ent.isRemoved()) {
                client.getSoundManager().stop(this);
                AMBIENT_LOOPS.remove(this.entityId);
                return;
            }
            this.x = ent.getX();
            this.y = ent.getY();
            this.z = ent.getZ();
        }
    }
}

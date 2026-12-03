package org.agmas.timegap;

import java.util.HashMap;
import java.util.Map;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import org.agmas.timegap.client.renderer.VendelaKnifeRenderer;
import org.agmas.timegap.content.item.RewindClockItem;
import org.agmas.timegap.init.ModEntities;
import org.agmas.timegap.init.ModItems;
import org.agmas.timegap.init.ModSounds;
import org.agmas.timegap.net.AnchorAmbientPayload;

public class TimeGapClient implements ClientModInitializer {

    private static final Map<Integer, AmbientLoopSound> AMBIENT_LOOPS = new HashMap<>();

    @Override
    public void onInitializeClient() {
        ItemProperties.register(ModItems.REWIND_CLOCK, TimeGap.id("active"),
                (stack, level, entity, seed) -> RewindClockItem.isActive(stack, level) ? 1.0F : 0.0F);

        EntityRendererRegistry.register(ModEntities.VENDELA_KNIFE, VendelaKnifeRenderer::new);

        ClientPlayNetworking.registerGlobalReceiver(AnchorAmbientPayload.TYPE, (payload, context) ->
                context.client().execute(() -> handleAmbient(payload)));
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

package org.agmas.timegap.cca;

import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.agmas.timegap.TimeGap;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentInitializer;
import org.ladysnake.cca.api.v3.entity.RespawnCopyStrategy;

public class TimeGapComponents implements EntityComponentInitializer {

    public static final ComponentKey<VendelaBodyComponent> VENDELA_BODY_KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(TimeGap.MOD_ID, "vendela_body"), VendelaBodyComponent.class);

    public static final ComponentKey<VendelaRecordComponent> VENDELA_RECORD_KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(TimeGap.MOD_ID, "vendela_record"), VendelaRecordComponent.class);

    public static VendelaBodyComponent getVendelaBody(PlayerBodyEntity body) {
        return body == null ? null : VENDELA_BODY_KEY.get(body);
    }

    public static final ComponentKey<TimeSlotComponent> TIME_SLOT_KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(TimeGap.MOD_ID, "time_slot"), TimeSlotComponent.class);

    public static final ComponentKey<AnchorReflectComponent> ANCHOR_REFLECT_KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(TimeGap.MOD_ID, "anchor_reflect"), AnchorReflectComponent.class);

    public static TimeSlotComponent getTimeSlot(Player player) {
        return player == null ? null : TIME_SLOT_KEY.get(player);
    }

    public static AnchorReflectComponent getAnchorReflect(Player player) {
        return player == null ? null : ANCHOR_REFLECT_KEY.get(player);
    }

    public static VendelaRecordComponent getRecord(Player player) {
        return player == null ? null : VENDELA_RECORD_KEY.get(player);
    }

    @Override
    public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
        registry.beginRegistration(PlayerBodyEntity.class, VENDELA_BODY_KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(VendelaBodyComponent::new);
        registry.beginRegistration(Player.class, VENDELA_RECORD_KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(VendelaRecordComponent::new);
        registry.beginRegistration(Player.class, TIME_SLOT_KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(TimeSlotComponent::new);
        registry.beginRegistration(Player.class, ANCHOR_REFLECT_KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(AnchorReflectComponent::new);
    }
}

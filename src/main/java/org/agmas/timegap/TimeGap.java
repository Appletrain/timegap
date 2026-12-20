package org.agmas.timegap;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.resources.ResourceLocation;
import org.agmas.timegap.init.ModEntities;
import org.agmas.timegap.init.ModItems;
import org.agmas.timegap.init.ModSounds;
import org.agmas.timegap.net.AnchorAmbientPayload;
import org.agmas.timegap.net.VendelaKnifeThrowReceiver;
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
        ModEntities.init();
        VendelaKnifeThrowReceiver.init();
        ModSounds.init();

        LOGGER.info("TimeGap loaded successfully!");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}

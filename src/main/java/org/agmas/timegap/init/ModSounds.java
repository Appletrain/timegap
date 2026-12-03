package org.agmas.timegap.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import org.agmas.timegap.TimeGap;

/**
 * TimeGap 音效注册。
 * 音频本体在 assets/timegap/sounds/ 下，由 sounds.json 声明。
 */
public class ModSounds {

    public static final SoundEvent ANCHOR_ACTIVATE = register("item.anchor_activate");
    public static final SoundEvent ANCHOR_AMBIENT = register("item.anchor_ambient");

    private static SoundEvent register(String path) {
        ResourceLocation id = TimeGap.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}

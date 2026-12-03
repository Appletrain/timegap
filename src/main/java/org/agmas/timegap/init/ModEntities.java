package org.agmas.timegap.init;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import org.agmas.timegap.TimeGap;
import org.agmas.timegap.content.entity.VendelaKnifeEntity;

public class ModEntities {

    @SuppressWarnings("deprecation")
    public static final EntityType<VendelaKnifeEntity> VENDELA_KNIFE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            TimeGap.id("vendela_knife"),
            FabricEntityTypeBuilder.<VendelaKnifeEntity>create(MobCategory.MISC, VendelaKnifeEntity::new)
                    .dimensions(EntityDimensions.fixed(0.2F, 0.2F))
                    .trackRangeBlocks(4)
                    .trackedUpdateRate(10)
                    .build());

    public static void init() {
    }
}

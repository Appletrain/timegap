package org.agmas.timegap.cca;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TimeSlotHistoryTest {
    @Test
    void resetCannotReuseWrappedPositions() {
        var history = new TimeSlotComponent(null);
        ResourceKey<Level> dim = ResourceKey.create(ResourceKey.<Level>createRegistryKey(
                ResourceLocation.parse("test:dimension")), ResourceLocation.parse("test:world"));
        assertNull(history.getSnapshot5s());
        for (int i = 1; i <= 101; ++i) history.recordPosition(dim, i, 0, 0, 0, 0);
        assertEquals(2, history.getSnapshot5s().x());
        history.clear();
        assertNull(history.getSnapshot5s());
        assertFalse(history.rewind());
        history.recordPosition(dim, 600, 0, 0, 0, 0);
        assertEquals(600, history.getSnapshot5s().x());
    }
}

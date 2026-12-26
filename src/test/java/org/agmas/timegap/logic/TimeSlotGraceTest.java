package org.agmas.timegap.logic;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TimeSlotGraceTest {
    @Test
    void confirmedDeathEndsBothVictimAndSourceGraceImmediately() {
        UUID victim = UUID.randomUUID();
        UUID killer = UUID.randomUUID();
        var grace = new TimeSlotAbilityHandler.Pending(victim, killer, null, 0, 100);
        assertTrue(grace.endsOnDeath(victim));
        assertTrue(grace.endsOnDeath(killer));
        assertFalse(grace.endsOnDeath(UUID.randomUUID()));

        var unsourced = new TimeSlotAbilityHandler.Pending(victim, null, null, 0, 100);
        assertTrue(unsourced.endsOnDeath(victim));
        assertFalse(unsourced.endsOnDeath(killer));
    }
}

package eu.minemania.watson.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class TimeStampTest
{
    private static Instant parse(String hover)
    {
        return Instant.ofEpochMilli(TimeStamp.parseTimeExpression(hover, "0.50/h ago"));
    }

    @Test
    void coreProtectTimesUseTheZoneOfTheServer()
    {
        Instant expected = Instant.parse("2026-12-26T19:03:07Z");
        assertEquals(expected, parse("2026-12-26 14:03:07 EST"));
        assertEquals(expected, parse("2026-12-26 13:03:07 CST"));
        assertEquals(expected, parse("2026-12-26 11:03:07 PST"));
        assertEquals(expected, parse("2026-12-26 20:03:07 CET"));
        assertEquals(expected, parse("2026-12-26 19:03:07 UTC"));
        assertEquals(expected, parse("2026-12-26 22:03:07 +03"));
        assertEquals(Instant.parse("2026-07-01T04:00:00Z"), parse("2026-07-01 00:00:00 EDT"));
    }

    @Test
    void allZonesCanBeUsed()
    {
        for (TimeStamp.Timezone timezone : TimeStamp.Timezone.values())
        {
            assertNotNull(ZoneId.of(timezone.getOffset()));
        }
        assertNull(TimeStamp.getZone("NOPE"));
    }
}

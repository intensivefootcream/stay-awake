package app.stayawake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** The Aster command table, plus every rejection path. */
public class AsterRequestTest {

    // ---- Accepted requests (exactly what Aster's Controls.java sends) ----

    @Test public void awakeOn_usesConfiguredDuration() {
        AsterRequest r = AsterRequest.parse("on", false, null);
        assertNotNull(r);
        assertEquals(AsterRequest.Kind.ON, r.kind);
        assertNull(r.minutes);
    }

    @Test public void awake30_startsThirtyMinutes() {
        AsterRequest r = AsterRequest.parse("on", true, 30);
        assertEquals(AsterRequest.Kind.ON, r.kind);
        assertEquals(Integer.valueOf(30), r.minutes);
    }

    @Test public void awake2h_startsOneHundredTwentyMinutes() {
        assertEquals(Integer.valueOf(120), AsterRequest.parse("on", true, 120).minutes);
    }

    @Test public void bounds_oneAndFourteenFortyAccepted() {
        assertNotNull(AsterRequest.parse("on", true, 1));
        assertNotNull(AsterRequest.parse("on", true, 1440));
    }

    @Test public void awakeOff() {
        assertEquals(AsterRequest.Kind.OFF, AsterRequest.parse("off", false, null).kind);
    }

    @Test public void awakeToggle_followsActualState() {
        AsterRequest r = AsterRequest.parse("toggle", false, null);
        assertEquals(AsterRequest.Kind.OFF, r.resolve(true));
        assertEquals(AsterRequest.Kind.ON, r.resolve(false));
    }

    @Test public void awakeStatus_neverChangesKind() {
        AsterRequest r = AsterRequest.parse("status", false, null);
        assertEquals(AsterRequest.Kind.STATUS, r.resolve(true));
        assertEquals(AsterRequest.Kind.STATUS, r.resolve(false));
    }

    // ---- Rejected requests: no state change ----

    @Test public void missingCommand_rejected() { assertNull(AsterRequest.parse(null, false, null)); }
    @Test public void unknownCommand_rejected() { assertNull(AsterRequest.parse("start", false, null)); }
    @Test public void wrongCase_rejected() { assertNull(AsterRequest.parse("ON", false, null)); }
    @Test public void zeroMinutes_rejected() { assertNull(AsterRequest.parse("on", true, 0)); }
    @Test public void negativeMinutes_rejected() { assertNull(AsterRequest.parse("on", true, -5)); }
    @Test public void tooManyMinutes_rejected() { assertNull(AsterRequest.parse("on", true, 1441)); }
    @Test public void minutesAsString_rejected() { assertNull(AsterRequest.parse("on", true, "30")); }
    @Test public void minutesAsLong_rejected() { assertNull(AsterRequest.parse("on", true, 30L)); }
    @Test public void nullMinutesExtra_rejected() { assertNull(AsterRequest.parse("on", true, null)); }
    @Test public void minutesWithOff_rejected() { assertNull(AsterRequest.parse("off", true, 30)); }
    @Test public void minutesWithToggle_rejected() { assertNull(AsterRequest.parse("toggle", true, 30)); }
    @Test public void minutesWithStatus_rejected() { assertNull(AsterRequest.parse("status", true, 30)); }

    // ---- Messages ----

    @Test public void onMessages() {
        assertEquals("On for 30 min", AsterRequest.onMessage(30));
        assertEquals("On for 2 h", AsterRequest.onMessage(120));
        assertEquals("On for 1 h 30 min", AsterRequest.onMessage(90));
        assertEquals("On for 24 h", AsterRequest.onMessage(1440));
        assertEquals("On until turned off", AsterRequest.onMessage(0));
    }

    @Test public void statusMessages() {
        long now = 1_000_000_000L;
        assertEquals("Off", AsterRequest.statusMessage(false, 0, now));
        assertEquals("On until turned off", AsterRequest.statusMessage(true, 0, now));
        assertEquals("On · 30 min left", AsterRequest.statusMessage(true, now + 30 * 60_000L, now));
        assertEquals("On · 1 h 42 min left", AsterRequest.statusMessage(true, now + 102 * 60_000L - 5_000, now));
        assertEquals("On · 1 min left", AsterRequest.statusMessage(true, now + 10_000, now));
    }
}

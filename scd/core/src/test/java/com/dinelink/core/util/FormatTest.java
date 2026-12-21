package com.dinelink.core.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Money and TimeFmt edge cases. */
public class FormatTest {

    @Test
    public void money() {
        assertEquals("Rs 0", Money.format(0));
        assertEquals("Rs 950", Money.format(950));
        assertEquals("Rs 5,309", Money.format(5309));
        assertEquals("Rs 214,300", Money.format(214300));
        assertEquals("Rs 1,234,567", Money.format(1234567));
    }

    @Test
    public void etaNeverNegative() {
        long now = 1_000_000_000L;
        assertEquals("Any moment now", TimeFmt.etaMillis(now, now));            // exactly due
        assertEquals("Any moment now", TimeFmt.etaMillis(now - 120_000, now));  // late
        assertEquals("Any moment now", TimeFmt.etaMillis(now + 59_000, now));   // under a minute
        assertEquals("~6 min", TimeFmt.etaMillis(now + 6 * 60_000 + 30_000, now));
    }

    @Test
    public void countUpTimer() {
        assertEquals("00:00", TimeFmt.countUpMillis(5000, 5000));
        assertEquals("04:12", TimeFmt.countUpMillis(0, 252_000));
        assertEquals("72:05", TimeFmt.countUpMillis(0, 72 * 60_000 + 5000));
        assertEquals("00:00", TimeFmt.countUpMillis(10_000, 0)); // clock skew: never negative
    }

    @Test
    public void relativeAndDuration() {
        assertEquals("Just now", TimeFmt.relativeMillis(0, 30_000));
        assertEquals("5 min ago", TimeFmt.relativeMillis(0, 5 * 60_000));
        assertEquals("2 h ago", TimeFmt.relativeMillis(0, 2 * 3_600_000));
        assertEquals("41 min", TimeFmt.durationMillis(0, 41 * 60_000));
        assertEquals("1 h 12 m", TimeFmt.durationMillis(0, 72 * 60_000));
    }
}

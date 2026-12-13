package com.travelmate.util;

import java.time.LocalTime;

public final class TimeUtils {
    private TimeUtils() {
    }

    /**
     * Two half-open intervals [s1,e1) and [s2,e2) overlap when s1 &lt; e2 and s2 &lt; e1.
     * Adjacent activities (one ends exactly when the next starts) do NOT overlap.
     */
    public static boolean overlaps(LocalTime s1, LocalTime e1, LocalTime s2, LocalTime e2) {
        if (s1 == null || e1 == null || s2 == null || e2 == null) {
            return false;
        }
        return s1.isBefore(e2) && s2.isBefore(e1);
    }
}

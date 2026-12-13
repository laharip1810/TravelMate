package com.travelmate.util;

import java.time.Month;
import java.time.format.TextStyle;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses human season strings such as "Oct–Mar", "May–Jun, Sep–Oct" or "Feb" into a set of months.
 * Ranges wrap around the year end. Unknown text yields an empty set (treated as "any time").
 */
public final class SeasonUtils {
    private static final Pattern RANGE = Pattern.compile("([A-Za-z]{3})[a-z]*\\s*(?:[–—-]|to)\\s*([A-Za-z]{3})[a-z]*");
    private static final Pattern SINGLE = Pattern.compile("\\b([A-Za-z]{3})[a-z]*\\b");

    private SeasonUtils() {
    }

    public static Month month(String abbrev) {
        for (Month m : Month.values()) {
            if (m.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).equalsIgnoreCase(abbrev)) {
                return m;
            }
        }
        return null;
    }

    public static Set<Month> months(String season) {
        Set<Month> out = EnumSet.noneOf(Month.class);
        if (season == null || season.isBlank()) {
            return out;
        }
        for (String part : season.split("[,;/]")) {
            Matcher r = RANGE.matcher(part.trim());
            if (r.find()) {
                Month a = month(r.group(1));
                Month b = month(r.group(2));
                if (a != null && b != null) {
                    Month m = a;
                    out.add(m);
                    while (m != b) {
                        m = m.plus(1);
                        out.add(m);
                    }
                    continue;
                }
            }
            Matcher s = SINGLE.matcher(part.trim());
            while (s.find()) {
                Month m = month(s.group(1));
                if (m != null) {
                    out.add(m);
                }
            }
        }
        return out;
    }

    /** True when the month is in season, or when the season text cannot be parsed. */
    public static boolean inSeason(String season, Month month) {
        Set<Month> months = months(season);
        return months.isEmpty() || months.contains(month);
    }
}

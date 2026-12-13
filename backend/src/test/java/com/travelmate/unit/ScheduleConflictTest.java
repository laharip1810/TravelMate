package com.travelmate.unit;

import com.travelmate.entity.ItineraryItem;
import com.travelmate.service.ItineraryService;
import com.travelmate.util.TimeUtils;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleConflictTest {

    private static LocalTime t(String s) {
        return LocalTime.parse(s);
    }

    private static ItineraryItem item(long id, int day, String start, String end) {
        ItineraryItem i = new ItineraryItem();
        i.setId(id);
        i.setDayNumber(day);
        i.setStartTime(start == null ? null : t(start));
        i.setEndTime(end == null ? null : t(end));
        i.setTitle("Item " + id);
        return i;
    }

    @Test
    void overlappingRangesConflict() {
        assertThat(TimeUtils.overlaps(t("09:00"), t("11:00"), t("10:30"), t("12:00"))).isTrue();
        assertThat(TimeUtils.overlaps(t("09:00"), t("12:00"), t("10:00"), t("11:00"))).isTrue();
    }

    @Test
    void adjacentActivitiesAreAllowed() {
        assertThat(TimeUtils.overlaps(t("09:00"), t("11:00"), t("11:00"), t("12:00"))).isFalse();
        assertThat(TimeUtils.overlaps(t("11:00"), t("12:00"), t("09:00"), t("11:00"))).isFalse();
    }

    @Test
    void untimedItemsNeverConflict() {
        assertThat(TimeUtils.overlaps(null, null, t("09:00"), t("10:00"))).isFalse();
    }

    @Test
    void detectsConflictsOnlyWithinTheSameDay() {
        List<ItineraryItem> items = List.of(
                item(1, 1, "09:00", "11:00"),
                item(2, 1, "10:00", "12:00"),
                item(3, 1, "12:00", "13:00"),   // adjacent to #2 -> fine
                item(4, 2, "10:00", "12:00"),   // same time as #2 but different day -> fine
                item(5, 1, null, null));
        Map<Long, List<Long>> conflicts = ItineraryService.detectConflicts(items);
        assertThat(conflicts).containsOnlyKeys(1L, 2L);
        assertThat(conflicts.get(1L)).containsExactly(2L);
        assertThat(conflicts.get(2L)).containsExactly(1L);
    }
}

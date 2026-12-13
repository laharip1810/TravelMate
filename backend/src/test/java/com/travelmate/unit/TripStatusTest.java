package com.travelmate.unit;

import com.travelmate.entity.enums.TripStatus;
import com.travelmate.service.impl.TripServiceImpl;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class TripStatusTest {
    private final LocalDate today = LocalDate.of(2026, 12, 12);

    @Test
    void transitionsBasedOnDates() {
        assertThat(TripServiceImpl.computeStatus(TripStatus.UPCOMING, today.minusDays(1), today.plusDays(1), today))
                .isEqualTo(TripStatus.ONGOING);
        assertThat(TripServiceImpl.computeStatus(TripStatus.ONGOING, today.minusDays(5), today.minusDays(1), today))
                .isEqualTo(TripStatus.COMPLETED);
        assertThat(TripServiceImpl.computeStatus(TripStatus.PLANNING, today.plusDays(3), today.plusDays(5), today))
                .isEqualTo(TripStatus.PLANNING);
    }

    @Test
    void cancelledTripsAreNeverChanged() {
        assertThat(TripServiceImpl.computeStatus(TripStatus.CANCELLED, today.minusDays(5), today.minusDays(1), today))
                .isEqualTo(TripStatus.CANCELLED);
    }
}

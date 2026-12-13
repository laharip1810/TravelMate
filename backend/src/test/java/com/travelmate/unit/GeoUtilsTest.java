package com.travelmate.unit;

import com.travelmate.util.GeoUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class GeoUtilsTest {

    @Test
    void samePointIsZero() {
        assertThat(GeoUtils.haversineKm(17.385, 78.4867, 17.385, 78.4867)).isEqualTo(0.0);
    }

    @Test
    void parisToLondonIsAbout344Km() {
        double km = GeoUtils.haversineKm(48.8566, 2.3522, 51.5074, -0.1278);
        assertThat(km).isCloseTo(343.5, within(2.0));
    }

    @Test
    void delhiToMumbaiIsAbout1150Km() {
        double km = GeoUtils.haversineKm(28.6139, 77.2090, 19.0760, 72.8777);
        assertThat(km).isCloseTo(1153, within(10.0));
    }

    @Test
    void distanceIsSymmetric() {
        double a = GeoUtils.haversineKm(1.3521, 103.8198, -33.8688, 151.2093);
        double b = GeoUtils.haversineKm(-33.8688, 151.2093, 1.3521, 103.8198);
        assertThat(a).isCloseTo(b, within(1e-9));
    }

    @Test
    void crossesAntimeridianCorrectly() {
        // Two points 1 degree of longitude apart across the 180th meridian at the equator (~111 km)
        assertThat(GeoUtils.haversineKm(0, 179.5, 0, -179.5)).isCloseTo(111.2, within(0.5));
    }

    @Test
    void rejectsInvalidCoordinates() {
        assertThatThrownBy(() -> GeoUtils.haversineKm(91, 0, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GeoUtils.haversineKm(0, 181, 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}

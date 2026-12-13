package com.travelmate.unit;

import com.travelmate.util.MapLinks;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class MapLinksTest {

    @Test
    void labelAddsContextOnceAndEndsWithIndia() {
        assertThat(MapLinks.label("Charminar", "Hyderabad", "Telangana")).isEqualTo("Charminar, Hyderabad, Telangana, India");
        assertThat(MapLinks.label("Hyderabad", "Hyderabad", "Telangana")).isEqualTo("Hyderabad, Telangana, India");
    }

    @Test
    void searchAndDirectionsUseMapsUrlsApi() {
        String label = MapLinks.label("Ramappa Temple", "Mulugu", "Telangana");
        assertThat(MapLinks.search(label))
                .startsWith("https://www.google.com/maps/search/?api=1&query=")
                .contains("Ramappa+Temple%2C+Mulugu%2C+Telangana%2C+India");
        assertThat(MapLinks.directions(label))
                .startsWith("https://www.google.com/maps/dir/?api=1&destination=")
                .doesNotContain("origin=");
        assertThat(MapLinks.directions("Hyderabad", "Warangal", "driving"))
                .contains("origin=Hyderabad").contains("destination=Warangal").endsWith("travelmode=driving");
    }

    @Test
    void routeUsesWaypointsAndCapsThem() {
        assertThat(MapLinks.route(List.of("A", "B", "C")))
                .isEqualTo("https://www.google.com/maps/dir/?api=1&origin=A&destination=C&waypoints=B");
        List<String> many = IntStream.range(0, 15).mapToObj(i -> "Stop" + i).toList();
        String url = MapLinks.route(many);
        assertThat(url).contains("origin=Stop0").contains("destination=Stop14");
        assertThat(url.split("%7C")).hasSize(MapLinks.MAX_WAYPOINTS);
        assertThat(MapLinks.route(List.of())).isNull();
        assertThat(MapLinks.route(List.of("Only"))).contains("destination=Only");
    }

    @Test
    void forPlaceBuildsAllThreeLinks() {
        var links = MapLinks.forPlace("Munnar, Kerala, India");
        assertThat(links.openInMaps()).contains("/search/");
        assertThat(links.directions()).contains("/dir/");
        assertThat(links.exploreNearby()).contains("tourist+attractions+near+Munnar");
    }
}

package com.travelmate.entity;

import com.travelmate.util.StringListConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A place travellers can visit. Factual fields that cannot be verified (opening hours, entry fees,
 * official website) are nullable and shown as "check locally" in the UI when empty.
 */
@Entity
@Table(name = "destinations")
@Getter @Setter @NoArgsConstructor
public class Destination {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String slug;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id")
    private State state;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_id")
    private District district;

    @Column(name = "nearest_town")
    private String nearestTown;

    @Column(nullable = false)
    private String country = "India";

    @Column(nullable = false)
    private String category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "coordinates_approximate", nullable = false)
    private boolean coordinatesApproximate = true;

    @Column(name = "main_image_url")
    private String mainImageUrl;

    @Convert(converter = StringListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<String> images = new ArrayList<>();

    @Column(name = "image_credit")
    private String imageCredit;

    @Column(name = "wikipedia_title")
    private String wikipediaTitle;

    @Column(name = "best_season")
    private String bestSeason;

    @Column(name = "recommended_duration_days")
    private Integer recommendedDurationDays;

    @Column(name = "estimated_daily_budget", nullable = false, precision = 14, scale = 2)
    private BigDecimal estimatedDailyBudget;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "budget_is_estimate", nullable = false)
    private boolean budgetIsEstimate = true;

    @Column(name = "budget_tier")
    private String budgetTier;

    @Column(nullable = false)
    private int popularity;

    @Convert(converter = StringListConverter.class)
    private List<String> tags = new ArrayList<>();

    /** Read-only raw column used for text search. */
    @Column(name = "tags", insertable = false, updatable = false)
    private String tagsText;

    @Column(name = "travel_tips", columnDefinition = "TEXT")
    private String travelTips;

    @Column(name = "opening_hours")
    private String openingHours;

    @Column(name = "entry_fee")
    private String entryFee;

    @Column(name = "official_website")
    private String officialWebsite;

    @Column(name = "source_name")
    private String sourceName;

    @Column(name = "source_url")
    private String sourceUrl;

    @Column(nullable = false, precision = 3, scale = 2)
    private BigDecimal rating = BigDecimal.ZERO;

    @Column(name = "review_count", nullable = false)
    private int reviewCount;

    @Column(nullable = false)
    private boolean featured;

    @OneToMany(mappedBy = "destination", fetch = FetchType.LAZY)
    @OrderBy("sortOrder ASC")
    private List<Attraction> attractions = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public String getStateName() {
        return state == null ? null : state.getName();
    }
}

package com.travelmate.entity;

import com.travelmate.entity.enums.ActivityCategory;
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

/** Something to do at a destination. Costs are always indicative estimates (or unknown = null). */
@Entity
@Table(name = "activities")
@Getter @Setter @NoArgsConstructor
public class Activity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_id")
    private Destination destination;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attraction_id")
    private Attraction attraction;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ActivityCategory category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "duration_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal durationHours = BigDecimal.valueOf(2);

    @Column(name = "estimated_cost", precision = 14, scale = 2)
    private BigDecimal estimatedCost;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "cost_is_estimate", nullable = false)
    private boolean costIsEstimate = true;

    @Column(name = "best_time")
    private String bestTime;

    @Convert(converter = StringListConverter.class)
    private List<String> tags = new ArrayList<>();

    @Column(nullable = false, precision = 3, scale = 2)
    private BigDecimal rating = BigDecimal.ZERO;

    @Column(name = "review_count", nullable = false)
    private int reviewCount;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** Coordinates come from the linked attraction when known, otherwise from the destination. */
    public BigDecimal resolvedLatitude() {
        if (attraction != null && attraction.getLatitude() != null) return attraction.getLatitude();
        return destination == null ? null : destination.getLatitude();
    }

    public BigDecimal resolvedLongitude() {
        if (attraction != null && attraction.getLongitude() != null) return attraction.getLongitude();
        return destination == null ? null : destination.getLongitude();
    }
}

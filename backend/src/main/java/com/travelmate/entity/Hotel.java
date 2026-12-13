package com.travelmate.entity;

import com.travelmate.entity.enums.PriceTier;
import com.travelmate.entity.enums.PropertyType;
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
 * A place to stay, listed for planning only. TravelMate does not hold inventory, take reservations
 * or quote live prices; price information is a tier plus optional indicative range.
 */
@Entity
@Table(name = "hotels")
@Getter @Setter @NoArgsConstructor
public class Hotel {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_id")
    private Destination destination;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "property_type", nullable = false)
    private PropertyType propertyType;

    @Enumerated(EnumType.STRING)
    @Column(name = "price_tier", nullable = false)
    private PriceTier priceTier;

    private String area;
    private String address;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitude;

    @Convert(converter = StringListConverter.class)
    @Column(length = 1000)
    private List<String> amenities = new ArrayList<>();

    private String website;

    @Column(name = "est_price_min", precision = 14, scale = 2)
    private BigDecimal estPriceMin;

    @Column(name = "est_price_max", precision = 14, scale = 2)
    private BigDecimal estPriceMax;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "source_name")
    private String sourceName;

    @Column(name = "user_contributed", nullable = false)
    private boolean userContributed;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(nullable = false)
    private boolean active = true;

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
}

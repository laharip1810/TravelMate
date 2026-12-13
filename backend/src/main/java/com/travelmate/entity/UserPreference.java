package com.travelmate.entity;

import com.travelmate.entity.enums.TravelStyle;
import com.travelmate.util.StringListConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "user_preferences")
@Getter @Setter @NoArgsConstructor
public class UserPreference {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "travel_style")
    private TravelStyle travelStyle;

    @Column(name = "preferred_currency", nullable = false, length = 3)
    private String preferredCurrency = "INR";

    @Convert(converter = StringListConverter.class)
    private List<String> interests = new ArrayList<>();

    @Column(name = "home_city")
    private String homeCity;

    @Column(name = "notifications_enabled", nullable = false)
    private boolean notificationsEnabled = true;
}

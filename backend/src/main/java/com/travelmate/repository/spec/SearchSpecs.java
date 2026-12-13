package com.travelmate.repository.spec;

import com.travelmate.entity.Activity;
import com.travelmate.entity.Destination;
import com.travelmate.entity.Hotel;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.ActivityCategory;
import com.travelmate.entity.enums.PriceTier;
import com.travelmate.entity.enums.PropertyType;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Criteria based search specifications. Using Criteria (instead of JPQL with ":param is null" tricks)
 * keeps the generated SQL portable between PostgreSQL and the H2 test database.
 */
public final class SearchSpecs {
    private SearchSpecs() {
    }

    static String like(String q) {
        return "%" + q.toLowerCase(Locale.ROOT).trim() + "%";
    }

    public static Specification<Destination> destinations(String q, Long stateId, Long districtId, String category,
                                                          BigDecimal minBudget, BigDecimal maxBudget) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            Join<Object, Object> state = root.join("state", JoinType.LEFT);
            Join<Object, Object> district = root.join("district", JoinType.LEFT);
            if (q != null) {
                String l = like(q);
                p.add(cb.or(
                        cb.like(cb.lower(root.<String>get("name")), l),
                        cb.like(cb.lower(root.<String>get("description")), l),
                        cb.like(cb.lower(root.<String>get("tagsText")), l),
                        cb.like(cb.lower(root.<String>get("nearestTown")), l),
                        cb.like(cb.lower(root.<String>get("category")), l),
                        cb.like(cb.lower(state.<String>get("name")), l),
                        cb.like(cb.lower(district.<String>get("name")), l)));
            }
            if (stateId != null) {
                p.add(cb.equal(state.get("id"), stateId));
            }
            if (districtId != null) {
                p.add(cb.equal(district.get("id"), districtId));
            }
            if (category != null) {
                p.add(cb.equal(cb.lower(root.<String>get("category")), category.toLowerCase(Locale.ROOT)));
            }
            if (minBudget != null) {
                p.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("estimatedDailyBudget"), minBudget));
            }
            if (maxBudget != null) {
                p.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("estimatedDailyBudget"), maxBudget));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    public static Specification<Activity> activities(String q, Long destinationId, Long stateId,
                                                     ActivityCategory category, BigDecimal maxCost) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            Join<Object, Object> dest = root.join("destination", JoinType.INNER);
            if (q != null) {
                String l = like(q);
                p.add(cb.or(cb.like(cb.lower(root.<String>get("name")), l),
                        cb.like(cb.lower(root.<String>get("description")), l),
                        cb.like(cb.lower(dest.<String>get("name")), l)));
            }
            if (destinationId != null) {
                p.add(cb.equal(dest.get("id"), destinationId));
            }
            if (stateId != null) {
                p.add(cb.equal(dest.get("state").get("id"), stateId));
            }
            if (category != null) {
                p.add(cb.equal(root.get("category"), category));
            }
            if (maxCost != null) {
                p.add(cb.or(cb.isNull(root.get("estimatedCost")),
                        cb.lessThanOrEqualTo(root.<BigDecimal>get("estimatedCost"), maxCost)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    public static Specification<Hotel> hotels(String q, Long destinationId, Long stateId, PropertyType type,
                                              PriceTier tier) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            Join<Object, Object> dest = root.join("destination", JoinType.INNER);
            p.add(cb.isTrue(root.get("active")));
            if (q != null) {
                String l = like(q);
                p.add(cb.or(cb.like(cb.lower(root.<String>get("name")), l),
                        cb.like(cb.lower(root.<String>get("area")), l),
                        cb.like(cb.lower(dest.<String>get("name")), l)));
            }
            if (destinationId != null) {
                p.add(cb.equal(dest.get("id"), destinationId));
            }
            if (stateId != null) {
                p.add(cb.equal(dest.get("state").get("id"), stateId));
            }
            if (type != null) {
                p.add(cb.equal(root.get("propertyType"), type));
            }
            if (tier != null) {
                p.add(cb.equal(root.get("priceTier"), tier));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    public static Specification<User> users(String q) {
        return (root, query, cb) -> {
            if (q == null || q.isBlank()) {
                return cb.conjunction();
            }
            String l = like(q);
            return cb.or(cb.like(cb.lower(root.<String>get("fullName")), l), cb.like(cb.lower(root.<String>get("email")), l));
        };
    }

    public static <T> Specification<T> statusEquals(Enum<?> status) {
        return (root, query, cb) -> status == null ? cb.conjunction() : cb.equal(root.get("status"), status);
    }
}

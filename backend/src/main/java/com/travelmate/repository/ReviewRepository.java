package com.travelmate.repository;

import com.travelmate.entity.Review;
import com.travelmate.entity.enums.ReviewStatus;
import com.travelmate.entity.enums.ReviewTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long>, JpaSpecificationExecutor<Review> {
    @EntityGraph(attributePaths = "user")
    List<Review> findByTargetTypeAndTargetIdAndStatusOrderByCreatedAtDesc(ReviewTargetType type, Long targetId, ReviewStatus status);

    @EntityGraph(attributePaths = "user")
    List<Review> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Review> findByUserIdAndTargetTypeAndTargetId(Long userId, ReviewTargetType type, Long targetId);

    @Query("select avg(r.rating), count(r) from Review r where r.targetType = :type and r.targetId = :id and r.status = com.travelmate.entity.enums.ReviewStatus.VISIBLE")
    List<Object[]> aggregate(@Param("type") ReviewTargetType type, @Param("id") Long id);

    @Override
    @EntityGraph(attributePaths = "user")
    Page<Review> findAll(Specification<Review> spec, Pageable pageable);
}

package com.travelmate.repository;

import com.travelmate.entity.Favourite;
import com.travelmate.entity.enums.FavouriteTargetType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FavouriteRepository extends JpaRepository<Favourite, Long> {
    List<Favourite> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Favourite> findByUserIdAndTargetTypeAndTargetId(Long userId, FavouriteTargetType type, Long targetId);
}

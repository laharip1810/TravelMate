package com.travelmate.repository;

import com.travelmate.entity.State;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StateRepository extends JpaRepository<State, Long> {
    Optional<State> findBySlug(String slug);

    Optional<State> findByCodeIgnoreCase(String code);

    Optional<State> findByNameIgnoreCase(String name);

    List<State> findAllByOrderByNameAsc();
}

package com.travelmate.repository;

import com.travelmate.entity.Destination;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DestinationRepository extends JpaRepository<Destination, Long>, JpaSpecificationExecutor<Destination> {
    @Override
    @EntityGraph(attributePaths = {"state", "district"})
    Page<Destination> findAll(Specification<Destination> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"state", "district"})
    Optional<Destination> findBySlug(String slug);

    @EntityGraph(attributePaths = {"state", "district"})
    @Query("select d from Destination d where d.id = :id")
    Optional<Destination> findWithStateById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"state", "district"})
    List<Destination> findTop12ByOrderByPopularityDesc();

    @EntityGraph(attributePaths = {"state", "district"})
    List<Destination> findTop12ByFeaturedTrueOrderByPopularityDesc();

    @EntityGraph(attributePaths = {"state", "district"})
    List<Destination> findByStateIdOrderByPopularityDesc(Long stateId);

    @EntityGraph(attributePaths = {"state", "district"})
    @Query("select d from Destination d")
    List<Destination> findAllWithState();

    boolean existsBySlug(String slug);

    long countByStateId(Long stateId);

    @Query("select d.state.id, count(d) from Destination d group by d.state.id")
    List<Object[]> countPerState();

    @Query("select distinct d.category from Destination d order by d.category")
    List<String> findDistinctCategories();
}

package org.somtech.repository;

import org.somtech.model.entity.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    @EntityGraph(
            value = "User.profile",
            type = EntityGraph.EntityGraphType.FETCH
    )
    Optional<User> findByUsername(String username);
    @EntityGraph(
            value = "User.profile",
            type = EntityGraph.EntityGraphType.FETCH
    )
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
    @EntityGraph(
            value = "User.profile",
            type = EntityGraph.EntityGraphType.FETCH
    )
    Optional<User> findByEmail(String email);
    // In UserRepository.java
    @Query("SELECT u FROM User u WHERE LOWER(u.username) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "OR LOWER(u.realName) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "OR LOWER(u.email) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "ORDER BY u.username ASC")
    List<User> findBySearchTerm(@Param("query") String query, Pageable pageable);
}

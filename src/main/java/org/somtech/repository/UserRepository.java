package org.somtech.repository;

import org.somtech.model.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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
}

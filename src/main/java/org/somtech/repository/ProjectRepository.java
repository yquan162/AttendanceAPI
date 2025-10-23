package org.somtech.repository;

import org.somtech.model.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    
    // Check if project name exists (case-insensitive)
    boolean existsByNameIgnoreCase(String name);
    
    // Find project by name
    Optional<Project> findByName(String name);
    
    // Find project with managers eagerly loaded
    @Query("SELECT p FROM Project p LEFT JOIN FETCH p.managers WHERE p.id = :id")
    Optional<Project> findByIdWithManagers(@Param("id") Long id);
    
    // Find all projects with managers (paginated)
    @Query("SELECT DISTINCT p FROM Project p LEFT JOIN FETCH p.managers")
    Page<Project> findAllWithManagers(Pageable pageable);
    
    // Find projects by manager user ID
    @Query("SELECT p FROM Project p JOIN p.managers pm WHERE pm.user.id = :userId")
    Page<Project> findByManagerUserId(@Param("userId") Long userId, Pageable pageable);
}

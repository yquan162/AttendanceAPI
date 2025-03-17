package org.somtech.repository;

import org.somtech.model.entity.UserAccessLevel;
import org.somtech.model.entity.UserAccessLevelId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserAccessLevelRepository extends JpaRepository<UserAccessLevel, UserAccessLevelId> {

    /**
     * Find all access levels assigned to a user
     */
    List<UserAccessLevel> findByUser_Id(Long userId);

    /**
     * Find all users assigned a specific access level
     */
    List<UserAccessLevel> findByAccessLevel_Level(Integer level);

    /**
     * Check if a user has a specific access level
     */
    boolean existsByUser_IdAndAccessLevel_Level(Long userId, Integer level);

    /**
     * Delete a specific access level from a user
     */
    void deleteByUser_IdAndAccessLevel_Level(Long userId, Integer level);

    /**
     * Find all access levels for a list of users
     */
    @Query("SELECT ual FROM UserAccessLevel ual WHERE ual.user.id IN :userIds")
    List<UserAccessLevel> findByUserIds(@Param("userIds") List<Long> userIds);
}
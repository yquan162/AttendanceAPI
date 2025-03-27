package org.somtech.repository;

import org.somtech.model.entity.RefreshToken;
import org.somtech.model.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByToken(String token);

    List<RefreshToken> findByUser(User user);

    @Query("SELECT rt FROM RefreshToken rt WHERE rt.user.id = :userId AND rt.isActive = true AND rt.revokedAt IS NULL AND rt.expiryDate > :now")
    List<RefreshToken> findActiveTokensByUser(@Param("userId") Long userId, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.isActive = false WHERE rt.expiryDate < :now AND rt.isActive = true")
    int deactivateExpiredTokens(@Param("now") Instant now);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.revokedAt = :now, rt.revokedByIp = :ip, rt.isActive = false WHERE rt.user.id = :userId AND rt.isActive = true")
    int revokeAllUserTokens(@Param("userId") Long userId, @Param("now") Instant now, @Param("ip") String ip);

    @Modifying
    @Query("DELETE FROM RefreshToken rt WHERE rt.expiryDate < :before")
    int deleteOldTokens(@Param("before") Instant before);

    @Modifying
    @Query("DELETE FROM RefreshToken rt WHERE rt.revokedAt IS NOT NULL")
    int deleteAllRevokedTokens();
}
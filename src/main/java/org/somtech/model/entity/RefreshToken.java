package org.somtech.model.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String token;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "expiry_date", nullable = false)
    private Instant expiryDate;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "issued_by_ip", nullable = false)
    private String issuedByIp;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoked_by_ip")
    private String revokedByIp;

    @Column(name = "replaced_by_token")
    private String replacedByToken;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    // Default constructor
    public RefreshToken() {
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Instant getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(Instant expiryDate) {
        this.expiryDate = expiryDate;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(Instant issuedAt) {
        this.issuedAt = issuedAt;
    }

    public String getIssuedByIp() {
        return issuedByIp;
    }

    public void setIssuedByIp(String issuedByIp) {
        this.issuedByIp = issuedByIp;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    public String getRevokedByIp() {
        return revokedByIp;
    }

    public void setRevokedByIp(String revokedByIp) {
        this.revokedByIp = revokedByIp;
    }

    public String getReplacedByToken() {
        return replacedByToken;
    }

    public void setReplacedByToken(String replacedByToken) {
        this.replacedByToken = replacedByToken;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    // Helper method to check if the token is expired
    public boolean isExpired() {
        return expiryDate.isBefore(Instant.now());
    }

    // Helper method to check if the token is revoked
    public boolean isRevoked() {
        return revokedAt != null;
    }

    // Method to check if the token is valid (not expired and not revoked)
    public boolean isValid() {
        return isActive && !isExpired() && !isRevoked();
    }
}
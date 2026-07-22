package com.jdinterview.model;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Refresh token lưu DB (chỉ lưu HASH của token, không lưu token thô) để có thể:
 * - thu hồi (revoke) khi đăng xuất / phát hiện lạm dụng,
 * - xoay vòng (rotation) mỗi lần refresh,
 * - phát hiện tái sử dụng token đã bị thu hồi (token reuse).
 */
@Entity
@Table(name = "refresh_token", indexes = @Index(columnList = "tokenHash"))
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;   // SHA-256 (hex) của token thô

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private Instant expiresAt;

    private boolean revoked = false;

    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getTokenHash() { return tokenHash; }
    public void setTokenHash(String h) { this.tokenHash = h; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant t) { this.expiresAt = t; }
    public boolean isRevoked() { return revoked; }
    public void setRevoked(boolean revoked) { this.revoked = revoked; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant t) { this.createdAt = t; }
}

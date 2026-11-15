package com.tasknexus.identity.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.tasknexus.identity.UserId;
import com.tasknexus.shared.domain.Uuids;

/**
 * Refresh token de una sesión. Solo se guarda el hash; el valor en claro lo tiene el navegador.
 * <p>
 * Cada uso lo rota: se revoca y se emite otro de la misma familia ({@code familyId}). Si alguien
 * presenta un token ya revocado, la familia entera se considera comprometida.
 * La revocación se hace con una actualización atómica en el repositorio
 * ({@link RefreshTokenRepository#revokeIfActive}), así que esta entidad no cambia tras crearse.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

	public static final int HASH_LENGTH = 64;

	@Id
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "family_id", nullable = false, updatable = false)
	private UUID familyId;

	@Column(name = "token_hash", nullable = false, updatable = false, length = HASH_LENGTH)
	private String tokenHash;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "expires_at", nullable = false, updatable = false)
	private Instant expiresAt;

	@Column(name = "revoked_at", updatable = false)
	private Instant revokedAt;

	protected RefreshToken() {
		// requerido por JPA
	}

	/** Primer token de una sesión nueva (login o registro). */
	public static RefreshToken startSession(UserId userId, String tokenHash, Instant now, Duration ttl) {
		return issue(userId, Uuids.v7(), tokenHash, now, ttl);
	}

	/** Sucesor de este token en la misma sesión. */
	public RefreshToken successor(String tokenHash, Instant now, Duration ttl) {
		return issue(userId(), familyId, tokenHash, now, ttl);
	}

	private static RefreshToken issue(UserId userId, UUID familyId, String tokenHash, Instant now, Duration ttl) {
		Objects.requireNonNull(userId, "userId");
		Objects.requireNonNull(now, "now");
		if (tokenHash == null || tokenHash.length() != HASH_LENGTH) {
			throw new IllegalArgumentException("El hash del token debe tener " + HASH_LENGTH + " caracteres");
		}
		if (ttl == null || ttl.isNegative() || ttl.isZero()) {
			throw new IllegalArgumentException("La duración del token debe ser positiva");
		}
		RefreshToken token = new RefreshToken();
		token.id = Uuids.v7();
		token.userId = userId.value();
		token.familyId = familyId;
		token.tokenHash = tokenHash;
		token.createdAt = now;
		token.expiresAt = now.plus(ttl);
		return token;
	}

	public boolean isRevoked() {
		return revokedAt != null;
	}

	public boolean isExpired(Instant now) {
		return !now.isBefore(expiresAt);
	}

	public UUID id() {
		return id;
	}

	public UserId userId() {
		return new UserId(userId);
	}

	public UUID familyId() {
		return familyId;
	}

	public String tokenHash() {
		return tokenHash;
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Instant expiresAt() {
		return expiresAt;
	}

	@Override
	public boolean equals(Object other) {
		return this == other || (other instanceof RefreshToken token && id != null && id.equals(token.id));
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(id);
	}

}

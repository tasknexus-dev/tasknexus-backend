package com.tasknexus.identity.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.tasknexus.identity.UserId;

/** Puerto de persistencia de los refresh tokens. */
public interface RefreshTokenRepository {

	RefreshToken save(RefreshToken token);

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	/**
	 * Revoca el token solo si sigue activo, de forma atómica.
	 * @return {@code false} si otra petición lo revocó antes (rotación concurrente)
	 */
	boolean revokeIfActive(UUID tokenId, Instant now);

	/** Revoca todos los tokens activos de una sesión. */
	int revokeFamily(UUID familyId, Instant now);

	/** Revoca todas las sesiones de un usuario (p. ej. al cambiar la contraseña). */
	int revokeAllOf(UserId userId, Instant now);

}

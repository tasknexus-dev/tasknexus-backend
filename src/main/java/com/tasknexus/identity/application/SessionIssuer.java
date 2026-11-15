package com.tasknexus.identity.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import com.tasknexus.identity.domain.RefreshToken;
import com.tasknexus.identity.domain.RefreshTokenRepository;
import com.tasknexus.identity.domain.User;

/**
 * Emite los tokens de una sesión. El refresh token son 32 bytes aleatorios (256 bits) en Base64URL;
 * en la base de datos solo se guarda su SHA-256. No hace falta un hash lento como BCrypt porque el
 * token no se puede adivinar por fuerza bruta.
 */
@Component
@EnableConfigurationProperties(RefreshTokenProperties.class)
class SessionIssuer {

	private static final int TOKEN_BYTES = 32;

	private final SecureRandom random = new SecureRandom();

	private final RefreshTokenRepository refreshTokens;

	private final AccessTokenIssuer accessTokens;

	private final RefreshTokenProperties properties;

	SessionIssuer(RefreshTokenRepository refreshTokens, AccessTokenIssuer accessTokens,
			RefreshTokenProperties properties) {
		this.refreshTokens = refreshTokens;
		this.accessTokens = accessTokens;
		this.properties = properties;
	}

	/** Abre una sesión nueva (login, registro, cambio de contraseña). */
	SessionTokens start(User user, Instant now) {
		String raw = newRawToken();
		RefreshToken token = refreshTokens.save(RefreshToken.startSession(user.id(), hash(raw), now, properties.ttl()));
		return new SessionTokens(accessTokens.issue(user, now), raw, token.expiresAt());
	}

	/** Continúa la sesión de {@code current}, que ya debe estar revocado. */
	SessionTokens rotate(RefreshToken current, User user, Instant now) {
		String raw = newRawToken();
		RefreshToken next = refreshTokens.save(current.successor(hash(raw), now, properties.ttl()));
		return new SessionTokens(accessTokens.issue(user, now), raw, next.expiresAt());
	}

	private String newRawToken() {
		byte[] bytes = new byte[TOKEN_BYTES];
		random.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	static String hash(String rawToken) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 no disponible", ex);
		}
	}

}

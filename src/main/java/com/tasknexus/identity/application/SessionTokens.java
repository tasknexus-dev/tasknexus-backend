package com.tasknexus.identity.application;

import java.time.Instant;

import com.tasknexus.identity.application.AccessTokenIssuer.AccessToken;

/**
 * Tokens de una sesión: el access token va en el cuerpo de la respuesta y el refresh token
 * (en claro, solo esta vez) en una cookie {@code httpOnly}.
 */
public record SessionTokens(AccessToken accessToken, String refreshToken, Instant refreshTokenExpiresAt) {

	@Override
	public String toString() {
		return "SessionTokens[accessTokenExpiresAt=" + accessToken.expiresAt() + ", refreshTokenExpiresAt="
				+ refreshTokenExpiresAt + "]";
	}

}

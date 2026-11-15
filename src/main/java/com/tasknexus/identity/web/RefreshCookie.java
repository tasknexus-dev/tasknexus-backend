package com.tasknexus.identity.web;

import java.time.Duration;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.tasknexus.identity.application.RefreshTokenProperties;
import com.tasknexus.identity.application.SessionTokens;

/**
 * Cookie del refresh token: {@code httpOnly} (JavaScript no la lee), {@code SameSite=Strict}
 * (no viaja en peticiones desde otros sitios) y limitada a {@code /api/v1/auth}.
 */
@Component
class RefreshCookie {

	static final String NAME = "tn_refresh";

	static final String PATH = "/api/v1/auth";

	private final RefreshTokenProperties properties;

	RefreshCookie(RefreshTokenProperties properties) {
		this.properties = properties;
	}

	String issue(SessionTokens tokens) {
		return build(tokens.refreshToken(), properties.ttl()).toString();
	}

	String clear() {
		return build("", Duration.ZERO).toString();
	}

	private ResponseCookie build(String value, Duration maxAge) {
		return ResponseCookie.from(NAME, value)
			.httpOnly(true)
			.secure(properties.cookieSecure())
			.sameSite("Strict")
			.path(PATH)
			.maxAge(maxAge)
			.build();
	}

}

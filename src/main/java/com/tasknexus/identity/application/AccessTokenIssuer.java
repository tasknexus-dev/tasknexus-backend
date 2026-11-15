package com.tasknexus.identity.application;

import java.time.Instant;

import com.tasknexus.identity.domain.User;

/** Puerto para emitir access tokens; la implementación con JWT está en infrastructure. */
public interface AccessTokenIssuer {

	AccessToken issue(User user, Instant now);

	record AccessToken(String value, Instant issuedAt, Instant expiresAt) {
	}

}

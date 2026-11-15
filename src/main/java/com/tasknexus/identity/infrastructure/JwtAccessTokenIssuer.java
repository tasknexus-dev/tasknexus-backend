package com.tasknexus.identity.infrastructure;

import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import com.tasknexus.identity.application.AccessTokenIssuer;
import com.tasknexus.identity.domain.User;
import com.tasknexus.shared.security.JwtProperties;

/** Emite access tokens JWT firmados con HS256. El {@code sub} es el ID del usuario. */
@Component
class JwtAccessTokenIssuer implements AccessTokenIssuer {

	private final JwtEncoder encoder;

	private final JwtProperties properties;

	JwtAccessTokenIssuer(JwtEncoder encoder, JwtProperties properties) {
		this.encoder = encoder;
		this.properties = properties;
	}

	@Override
	public AccessToken issue(User user, Instant now) {
		Instant expiresAt = now.plus(properties.accessTokenTtl());
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(properties.issuer())
			.subject(user.id().toString())
			.issuedAt(now)
			.expiresAt(expiresAt)
			.claim("name", user.name())
			.claim("email", user.email().value())
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new AccessToken(value, now, expiresAt);
	}

}

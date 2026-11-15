package com.tasknexus.shared.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Codificador y decodificador de JWT con una clave HMAC compartida. El decodificador lo usa el
 * resource server para validar cada petición; el codificador lo usa identity para emitir tokens.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
class JwtConfig {

	static final int MIN_SECRET_BYTES = 32;

	private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);

	private final SecretKey signingKey;

	JwtConfig(JwtProperties properties) {
		this.signingKey = signingKey(properties.secret());
	}

	@Bean
	JwtEncoder jwtEncoder() {
		return new NimbusJwtEncoder(new ImmutableSecret<>(signingKey));
	}

	@Bean
	JwtDecoder jwtDecoder(JwtProperties properties) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(signingKey).macAlgorithm(MacAlgorithm.HS256).build();
		// Comprueba exp/nbf (con 60 s de margen) y que el emisor sea el nuestro.
		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer()));
		return decoder;
	}

	static SecretKey signingKey(String secret) {
		byte[] bytes;
		if (secret == null || secret.isBlank()) {
			log.warn("tasknexus.security.jwt.secret no está definido: se usa una clave aleatoria. "
					+ "Define JWT_SECRET fuera de desarrollo.");
			bytes = new byte[MIN_SECRET_BYTES * 2];
			new SecureRandom().nextBytes(bytes);
		}
		else {
			bytes = secret.getBytes(StandardCharsets.UTF_8);
			if (bytes.length < MIN_SECRET_BYTES) {
				throw new IllegalStateException(
						"tasknexus.security.jwt.secret debe tener al menos " + MIN_SECRET_BYTES + " bytes");
			}
		}
		return new SecretKeySpec(bytes, "HmacSHA256");
	}

}

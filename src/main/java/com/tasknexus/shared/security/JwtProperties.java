package com.tasknexus.shared.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuración de los access tokens (JWT firmados con HMAC-SHA256).
 *
 * @param secret clave de firma, de al menos 32 bytes. Vacía solo en desarrollo: se genera una
 * aleatoria al arrancar (los access tokens dejan de valer al reiniciar; el refresh token los renueva)
 * @param issuer valor del claim {@code iss}
 * @param accessTokenTtl duración de cada access token
 */
@ConfigurationProperties("tasknexus.security.jwt")
public record JwtProperties(String secret, @DefaultValue("tasknexus") String issuer,
		@DefaultValue("15m") Duration accessTokenTtl) {

}

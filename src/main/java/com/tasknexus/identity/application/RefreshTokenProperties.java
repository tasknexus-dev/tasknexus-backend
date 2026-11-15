package com.tasknexus.identity.application;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuración de los refresh tokens.
 *
 * @param ttl duración de cada refresh token; cada uso lo renueva (sesión deslizante)
 * @param cookieSecure marca la cookie como {@code Secure}. Los navegadores la aceptan también en
 * {@code http://localhost}, así que solo hace falta desactivarla para acceder por otro host sin HTTPS
 */
@ConfigurationProperties("tasknexus.security.refresh-token")
public record RefreshTokenProperties(@DefaultValue("14d") Duration ttl, @DefaultValue("true") boolean cookieSecure) {

}

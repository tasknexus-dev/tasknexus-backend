package com.tasknexus.shared.security;

import org.springframework.security.core.AuthenticationException;

/**
 * Fallo de autenticación con un código estable para el frontend (credenciales incorrectas,
 * refresh token inválido…). Se traduce a HTTP 401.
 */
public class AuthenticationFailedException extends AuthenticationException {

	private final String code;

	public AuthenticationFailedException(String code, String message) {
		super(message);
		this.code = code;
	}

	public String code() {
		return code;
	}

}

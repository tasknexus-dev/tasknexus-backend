package com.tasknexus.identity.application;

import java.nio.charset.StandardCharsets;

import com.tasknexus.shared.domain.DomainException;

/** Reglas de las contraseñas en claro, antes de cifrarlas. */
public final class PasswordPolicy {

	public static final int MIN_LENGTH = 8;

	/** BCrypt solo usa los primeros 72 bytes; más allá se rechaza para no dar falsa seguridad. */
	public static final int MAX_BYTES = 72;

	private PasswordPolicy() {
	}

	static void check(String password) {
		if (password == null || password.codePointCount(0, password.length()) < MIN_LENGTH
				|| password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES || password.isBlank()) {
			throw new DomainException("user.password.weak", "La contraseña debe tener entre " + MIN_LENGTH + " y "
					+ MAX_BYTES + " caracteres");
		}
	}

}

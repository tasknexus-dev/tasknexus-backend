package com.tasknexus.identity.domain;

import java.util.Locale;
import java.util.regex.Pattern;

import com.tasknexus.shared.domain.DomainException;

/** Correo electrónico normalizado (sin espacios y en minúsculas). Si existe, es válido. */
public record Email(String value) {

	public static final int MAX_LENGTH = 255;

	private static final Pattern FORMAT = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

	public Email {
		if (value == null) {
			throw invalid(null);
		}
		value = value.strip().toLowerCase(Locale.ROOT);
		if (value.length() > MAX_LENGTH || !FORMAT.matcher(value).matches()) {
			throw invalid(value);
		}
	}

	private static DomainException invalid(String value) {
		return new DomainException("user.email.invalid", "El correo electrónico no es válido: " + value);
	}

	@Override
	public String toString() {
		return value;
	}

}

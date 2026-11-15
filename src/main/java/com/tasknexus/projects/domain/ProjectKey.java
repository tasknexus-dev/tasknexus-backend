package com.tasknexus.projects.domain;

import java.util.Locale;
import java.util.regex.Pattern;

import com.tasknexus.shared.domain.DomainException;

/** Clave única del proyecto (p. ej. {@code TN}): 2–10 caracteres, empieza por letra, solo A–Z y 0–9. */
public record ProjectKey(String value) {

	public static final int MAX_LENGTH = 10;

	private static final Pattern FORMAT = Pattern.compile("^[A-Z][A-Z0-9]{1,9}$");

	public ProjectKey {
		if (value == null) {
			throw invalid(null);
		}
		value = value.strip().toUpperCase(Locale.ROOT);
		if (!FORMAT.matcher(value).matches()) {
			throw invalid(value);
		}
	}

	private static DomainException invalid(String value) {
		return new DomainException("project.key.invalid",
				"La clave del proyecto debe tener 2–10 caracteres, empezar por letra y usar solo A–Z y 0–9: " + value);
	}

	@Override
	public String toString() {
		return value;
	}

}

package com.tasknexus.shared.domain;

/** Comprobaciones reutilizables para invariantes de texto. */
public final class Validations {

	private Validations() {
	}

	/** Texto obligatorio: se recortan los espacios; vacío o demasiado largo lanza {@link DomainException}. */
	public static String requireText(String value, int maxLength, String code, String message) {
		if (value == null || value.isBlank()) {
			throw new DomainException(code, message);
		}
		String stripped = value.strip();
		if (stripped.length() > maxLength) {
			throw new DomainException(code, message);
		}
		return stripped;
	}

	/** Texto opcional: vacío se guarda como {@code null}; demasiado largo lanza {@link DomainException}. */
	public static String optionalText(String value, int maxLength, String code, String message) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String stripped = value.strip();
		if (stripped.length() > maxLength) {
			throw new DomainException(code, message);
		}
		return stripped;
	}

}

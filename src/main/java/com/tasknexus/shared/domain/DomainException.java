package com.tasknexus.shared.domain;

/**
 * Violación de una regla de negocio. El {@code code} es estable (para el frontend y las pruebas);
 * el mensaje es legible para el usuario.
 */
public class DomainException extends RuntimeException {

	private final String code;

	public DomainException(String code, String message) {
		super(message);
		this.code = code;
	}

	public String code() {
		return code;
	}

}

package com.tasknexus.shared.domain;

/** La operación choca con el estado actual (p. ej. un dato único ya existe). Se traduce a HTTP 409. */
public class ConflictException extends DomainException {

	public ConflictException(String code, String message) {
		super(code, message);
	}

}

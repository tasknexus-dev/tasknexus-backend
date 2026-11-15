package com.tasknexus.shared.domain;

/** El recurso no existe o el usuario no puede verlo. Se traduce a HTTP 404. */
public class NotFoundException extends DomainException {

	public NotFoundException(String code, String message) {
		super(code, message);
	}

}

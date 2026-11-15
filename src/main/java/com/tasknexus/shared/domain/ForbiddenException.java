package com.tasknexus.shared.domain;

/**
 * El usuario puede ver el recurso, pero su rol no le permite esta operación. Se traduce a HTTP 403.
 * Si ni siquiera puede verlo, se usa {@link NotFoundException} para no revelar que existe.
 */
public class ForbiddenException extends DomainException {

	public ForbiddenException(String code, String message) {
		super(code, message);
	}

}

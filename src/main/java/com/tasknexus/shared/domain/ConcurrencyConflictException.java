package com.tasknexus.shared.domain;

/** El cliente intentó modificar una versión desactualizada de un agregado (se traducirá a HTTP 409). */
public class ConcurrencyConflictException extends ConflictException {

	public ConcurrencyConflictException(String aggregate, long expectedVersion, long actualVersion) {
		super("concurrency.conflict",
				"%s fue modificado por otra persona (versión esperada %d, actual %d). Recarga e inténtalo de nuevo."
					.formatted(aggregate, expectedVersion, actualVersion));
	}

}

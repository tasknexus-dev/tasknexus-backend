package com.tasknexus.identity;

import java.util.Objects;
import java.util.UUID;

import com.tasknexus.shared.domain.Uuids;

/** Identificador de usuario. Parte de la API pública de identity: los demás contextos referencian usuarios por este ID. */
public record UserId(UUID value) {

	public UserId {
		Objects.requireNonNull(value, "value");
	}

	public static UserId newId() {
		return new UserId(Uuids.v7());
	}

	public static UserId of(String value) {
		return new UserId(UUID.fromString(value));
	}

	@Override
	public String toString() {
		return value.toString();
	}

}

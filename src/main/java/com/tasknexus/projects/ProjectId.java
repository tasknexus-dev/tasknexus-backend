package com.tasknexus.projects;

import java.util.Objects;
import java.util.UUID;

import com.tasknexus.shared.domain.Uuids;

/** Identificador de proyecto. Parte de la API pública de projects. */
public record ProjectId(UUID value) {

	public ProjectId {
		Objects.requireNonNull(value, "value");
	}

	public static ProjectId newId() {
		return new ProjectId(Uuids.v7());
	}

	public static ProjectId of(String value) {
		return new ProjectId(UUID.fromString(value));
	}

	@Override
	public String toString() {
		return value.toString();
	}

}

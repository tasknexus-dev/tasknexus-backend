package com.tasknexus.work;

import java.util.Objects;
import java.util.UUID;

import com.tasknexus.shared.domain.Uuids;

/** Identificador de tarea. Parte de la API pública de work. */
public record TaskId(UUID value) {

	public TaskId {
		Objects.requireNonNull(value, "value");
	}

	public static TaskId newId() {
		return new TaskId(Uuids.v7());
	}

	public static TaskId of(String value) {
		return new TaskId(UUID.fromString(value));
	}

	@Override
	public String toString() {
		return value.toString();
	}

}

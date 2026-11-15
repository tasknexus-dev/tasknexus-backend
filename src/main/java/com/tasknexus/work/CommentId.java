package com.tasknexus.work;

import java.util.Objects;
import java.util.UUID;

import com.tasknexus.shared.domain.Uuids;

/** Identificador de comentario. Parte de la API pública de work. */
public record CommentId(UUID value) {

	public CommentId {
		Objects.requireNonNull(value, "value");
	}

	public static CommentId newId() {
		return new CommentId(Uuids.v7());
	}

	@Override
	public String toString() {
		return value.toString();
	}

}

package com.tasknexus.identity;

import java.util.Objects;

/** Datos públicos de un usuario para otros contextos (miembros, responsables, autores…). */
public record UserSummary(UserId id, String name, String email, String avatarUrl) {

	public UserSummary {
		Objects.requireNonNull(id, "id");
	}

}

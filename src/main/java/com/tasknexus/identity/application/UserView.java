package com.tasknexus.identity.application;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.identity.domain.User;

/** Datos de un usuario que salen de la capa de aplicación (nunca el hash de la contraseña). */
public record UserView(UserId id, String name, String email, String avatarUrl, Instant createdAt) {

	static UserView from(User user) {
		return new UserView(user.id(), user.name(), user.email().value(), user.avatarUrl().orElse(null),
				user.createdAt());
	}

}

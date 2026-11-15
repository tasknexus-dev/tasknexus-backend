package com.tasknexus.identity.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.tasknexus.identity.UserId;

/** Puerto de persistencia del agregado User (la implementación está en infrastructure). */
public interface UserRepository {

	User save(User user);

	Optional<User> findById(UserId id);

	List<User> findAllById(Collection<UserId> ids);

	Optional<User> findByEmail(Email email);

	boolean existsByEmail(Email email);

	/**
	 * Usuarios activos cuyo nombre contiene {@code term} o cuyo correo empieza por él, ordenados por
	 * nombre. {@code term} llega ya en minúsculas.
	 */
	List<User> searchActive(String term, int limit);

}

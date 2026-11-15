package com.tasknexus.identity.domain;

import java.util.Optional;

import com.tasknexus.identity.UserId;

/** Puerto de persistencia del agregado User (la implementación está en infrastructure). */
public interface UserRepository {

	User save(User user);

	Optional<User> findById(UserId id);

	Optional<User> findByEmail(Email email);

	boolean existsByEmail(Email email);

}

package com.tasknexus.identity.infrastructure;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.tasknexus.identity.UserId;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;

/**
 * Adaptador JPA del puerto {@link UserRepository}. Spring Data implementa los métodos del puerto
 * ({@code save}, {@code findByEmail}…); los métodos {@code default} traducen los IDs tipados.
 */
interface JpaUserRepository extends Repository<User, UUID>, UserRepository {

	Optional<User> findById(UUID id);

	@Override
	default Optional<User> findById(UserId id) {
		return findById(id.value());
	}

}

package com.tasknexus.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.tasknexus.RepositoryTest;
import com.tasknexus.identity.domain.Email;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;

@RepositoryTest
class UserRepositoryTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	@Autowired
	private UserRepository users;

	@Autowired
	private EntityManager entityManager;

	@Test
	void savesAndFindsByIdAndEmail() {
		User saved = users.save(User.register("Ana", new Email("Ana@Example.com"), "hash", NOW));
		entityManager.flush();
		entityManager.clear();

		User found = users.findById(saved.id()).orElseThrow();
		assertThat(found.email().value()).isEqualTo("ana@example.com");
		assertThat(found.createdAt()).isEqualTo(NOW);
		assertThat(found.version()).isZero();
		assertThat(users.findByEmail(new Email("ANA@example.com"))).contains(found);
		assertThat(users.existsByEmail(new Email("ana@example.com"))).isTrue();
		assertThat(users.existsByEmail(new Email("otro@example.com"))).isFalse();
	}

	@Test
	void emailIsUniqueIgnoringCase() {
		users.save(User.register("Ana", new Email("ana@example.com"), "hash", NOW));
		entityManager.flush();

		users.save(User.register("Otra Ana", new Email("ANA@example.com"), "hash", NOW));
		assertThatThrownBy(entityManager::flush).isInstanceOf(PersistenceException.class);
	}

}

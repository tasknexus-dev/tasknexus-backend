package com.tasknexus.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.tasknexus.RepositoryTest;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.domain.Email;
import com.tasknexus.identity.domain.RefreshToken;
import com.tasknexus.identity.domain.RefreshTokenRepository;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;

@RepositoryTest
class RefreshTokenRepositoryTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	private static final Duration TTL = Duration.ofDays(14);

	@Autowired
	private RefreshTokenRepository tokens;

	@Autowired
	private UserRepository users;

	private UserId ana;

	@BeforeEach
	void createUser() {
		ana = users.save(User.register("Ana", new Email("ana@example.com"), "hash", NOW)).id();
	}

	private static String hash(char c) {
		return String.valueOf(c).repeat(64);
	}

	@Test
	void findsTokenByHash() {
		RefreshToken saved = tokens.save(RefreshToken.startSession(ana, hash('a'), NOW, TTL));

		assertThat(tokens.findByTokenHash(hash('a'))).get()
			.satisfies(found -> {
				assertThat(found.id()).isEqualTo(saved.id());
				assertThat(found.userId()).isEqualTo(ana);
				assertThat(found.isRevoked()).isFalse();
			});
		assertThat(tokens.findByTokenHash(hash('z'))).isEmpty();
	}

	@Test
	void revokesOnlyOnce() {
		RefreshToken token = tokens.save(RefreshToken.startSession(ana, hash('a'), NOW, TTL));

		assertThat(tokens.revokeIfActive(token.id(), NOW)).isTrue();
		assertThat(tokens.revokeIfActive(token.id(), NOW)).isFalse();
		assertThat(tokens.findByTokenHash(hash('a'))).get().extracting(RefreshToken::isRevoked).isEqualTo(true);
	}

	@Test
	void revokesAWholeFamilyButNotOtherSessions() {
		RefreshToken first = tokens.save(RefreshToken.startSession(ana, hash('a'), NOW, TTL));
		tokens.save(first.successor(hash('b'), NOW, TTL));
		tokens.save(RefreshToken.startSession(ana, hash('c'), NOW, TTL));

		assertThat(tokens.revokeFamily(first.familyId(), NOW)).isEqualTo(2);

		assertThat(tokens.findByTokenHash(hash('b'))).get().extracting(RefreshToken::isRevoked).isEqualTo(true);
		assertThat(tokens.findByTokenHash(hash('c'))).get().extracting(RefreshToken::isRevoked).isEqualTo(false);
	}

	@Test
	void revokesEverySessionOfAUser() {
		tokens.save(RefreshToken.startSession(ana, hash('a'), NOW, TTL));
		tokens.save(RefreshToken.startSession(ana, hash('b'), NOW, TTL));

		assertThat(tokens.revokeAllOf(ana, NOW)).isEqualTo(2);
		assertThat(tokens.revokeAllOf(ana, NOW)).isZero();
	}

}

package com.tasknexus.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.tasknexus.identity.UserId;

class RefreshTokenTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	private static final Duration TTL = Duration.ofDays(14);

	private static final String HASH_A = "a".repeat(64);

	private static final String HASH_B = "b".repeat(64);

	private final UserId user = UserId.newId();

	@Test
	void startsANewSessionFamily() {
		RefreshToken first = RefreshToken.startSession(user, HASH_A, NOW, TTL);
		RefreshToken other = RefreshToken.startSession(user, HASH_B, NOW, TTL);

		assertThat(first.userId()).isEqualTo(user);
		assertThat(first.expiresAt()).isEqualTo(NOW.plus(TTL));
		assertThat(first.isRevoked()).isFalse();
		assertThat(first.familyId()).isNotEqualTo(other.familyId());
	}

	@Test
	void successorKeepsTheFamilyAndRenewsExpiry() {
		RefreshToken first = RefreshToken.startSession(user, HASH_A, NOW, TTL);
		Instant later = NOW.plus(Duration.ofDays(3));

		RefreshToken next = first.successor(HASH_B, later, TTL);

		assertThat(next.familyId()).isEqualTo(first.familyId());
		assertThat(next.userId()).isEqualTo(user);
		assertThat(next.id()).isNotEqualTo(first.id());
		assertThat(next.expiresAt()).isEqualTo(later.plus(TTL));
	}

	@Test
	void expiresExactlyAtItsExpiryInstant() {
		RefreshToken token = RefreshToken.startSession(user, HASH_A, NOW, TTL);

		assertThat(token.isExpired(NOW.plus(TTL).minusSeconds(1))).isFalse();
		assertThat(token.isExpired(NOW.plus(TTL))).isTrue();
	}

	@Test
	void rejectsMalformedHashOrDuration() {
		assertThatThrownBy(() -> RefreshToken.startSession(user, "corto", NOW, TTL))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> RefreshToken.startSession(user, HASH_A, NOW, Duration.ZERO))
			.isInstanceOf(IllegalArgumentException.class);
	}

}

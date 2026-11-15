package com.tasknexus.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.tasknexus.identity.events.UserRegistered;
import com.tasknexus.shared.domain.DomainException;

class UserTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	@Test
	void emailIsNormalizedToLowercaseWithoutSpaces() {
		assertThat(new Email("  Ana.Perez@Example.COM ").value()).isEqualTo("ana.perez@example.com");
	}

	@Test
	void rejectsInvalidEmails() {
		for (String invalid : new String[] { null, "", "ana", "ana@", "@example.com", "ana@example", "a b@x.com" }) {
			assertThatThrownBy(() -> new Email(invalid)).isInstanceOf(DomainException.class)
				.extracting("code")
				.isEqualTo("user.email.invalid");
		}
	}

	@Test
	void registerCreatesEnabledUserAndEmitsEvent() {
		User user = User.register("  Ana  ", new Email("ana@example.com"), "$2a$hash", NOW);

		assertThat(user.name()).isEqualTo("Ana");
		assertThat(user.isEnabled()).isTrue();
		assertThat(user.createdAt()).isEqualTo(NOW);
		assertThat(user.peekDomainEvents()).singleElement()
			.isEqualTo(new UserRegistered(user.id(), "Ana", "ana@example.com", NOW));
	}

	@Test
	void rejectsBlankNameAndMissingHash() {
		Email email = new Email("ana@example.com");
		assertThatThrownBy(() -> User.register(" ", email, "hash", NOW)).extracting("code")
			.isEqualTo("user.name.invalid");
		assertThatThrownBy(() -> User.register("Ana", email, " ", NOW)).extracting("code")
			.isEqualTo("user.password.missing");
	}

	@Test
	void updateProfileTreatsBlankAvatarAsNone() {
		User user = User.register("Ana", new Email("ana@example.com"), "hash", NOW);
		Instant later = NOW.plusSeconds(60);

		user.updateProfile("Ana Pérez", "  ", later);

		assertThat(user.name()).isEqualTo("Ana Pérez");
		assertThat(user.avatarUrl()).isEmpty();
		assertThat(user.updatedAt()).isEqualTo(later);
	}

}

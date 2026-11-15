package com.tasknexus.identity.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import com.tasknexus.identity.UserId;
import com.tasknexus.identity.events.UserRegistered;
import com.tasknexus.shared.domain.AggregateRoot;
import com.tasknexus.shared.domain.DomainException;
import com.tasknexus.shared.domain.Validations;

/** Agregado User: una persona registrada en TaskNexus. */
@Entity
@Table(name = "users")
public class User extends AggregateRoot {

	public static final int NAME_MAX = 100;

	public static final int AVATAR_URL_MAX = 500;

	@Id
	private UUID id;

	@Column(nullable = false, length = NAME_MAX)
	private String name;

	@Column(nullable = false, length = Email.MAX_LENGTH)
	private Email email;

	@Column(name = "password_hash", nullable = false, length = 100)
	private String passwordHash;

	@Column(name = "avatar_url", length = AVATAR_URL_MAX)
	private String avatarUrl;

	@Column(nullable = false)
	private boolean enabled;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	// No se llama "version": Spring Data leería el método version() (0 si es nulo) y trataría
	// la entidad nueva como existente, haciendo merge en lugar de persist.
	@Version
	@Column(name = "version")
	private Long lockVersion;

	protected User() {
		// requerido por JPA
	}

	/** Registra un usuario. La contraseña llega ya cifrada: el dominio nunca ve la contraseña en claro. */
	public static User register(String name, Email email, String passwordHash, Instant now) {
		User user = new User();
		user.id = UserId.newId().value();
		user.name = validName(name);
		user.email = Objects.requireNonNull(email, "email");
		user.passwordHash = validHash(passwordHash);
		user.enabled = true;
		user.createdAt = Objects.requireNonNull(now, "now");
		user.updatedAt = now;
		user.registerEvent(new UserRegistered(user.id(), user.name, email.value(), now));
		return user;
	}

	public void updateProfile(String name, String avatarUrl, Instant now) {
		this.name = validName(name);
		this.avatarUrl = Validations.optionalText(avatarUrl, AVATAR_URL_MAX, "user.avatar.invalid",
				"La URL del avatar admite como máximo " + AVATAR_URL_MAX + " caracteres");
		this.updatedAt = now;
	}

	public void changePasswordHash(String passwordHash, Instant now) {
		this.passwordHash = validHash(passwordHash);
		this.updatedAt = now;
	}

	public void disable(Instant now) {
		this.enabled = false;
		this.updatedAt = now;
	}

	public void enable(Instant now) {
		this.enabled = true;
		this.updatedAt = now;
	}

	private static String validName(String name) {
		return Validations.requireText(name, NAME_MAX, "user.name.invalid",
				"El nombre es obligatorio y admite como máximo " + NAME_MAX + " caracteres");
	}

	private static String validHash(String passwordHash) {
		if (passwordHash == null || passwordHash.isBlank()) {
			throw new DomainException("user.password.missing", "Falta la contraseña cifrada");
		}
		return passwordHash;
	}

	public UserId id() {
		return new UserId(id);
	}

	public String name() {
		return name;
	}

	public Email email() {
		return email;
	}

	public String passwordHash() {
		return passwordHash;
	}

	public Optional<String> avatarUrl() {
		return Optional.ofNullable(avatarUrl);
	}

	public boolean isEnabled() {
		return enabled;
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Instant updatedAt() {
		return updatedAt;
	}

	public long version() {
		return lockVersion == null ? 0 : lockVersion;
	}

	@Override
	public boolean equals(Object other) {
		return this == other || (other instanceof User user && id != null && id.equals(user.id));
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(id);
	}

}

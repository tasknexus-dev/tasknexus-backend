package com.tasknexus.identity.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.domain.Email;
import com.tasknexus.identity.domain.RefreshToken;
import com.tasknexus.identity.domain.RefreshTokenRepository;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;
import com.tasknexus.shared.application.DomainEventPublisher;
import com.tasknexus.shared.domain.ConflictException;
import com.tasknexus.shared.domain.DomainException;
import com.tasknexus.shared.security.AuthenticationFailedException;

/** Casos de uso de autenticación: registro, login, renovación de sesión y logout. */
@Service
public class AuthService {

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);

	private final UserRepository users;

	private final RefreshTokenRepository refreshTokens;

	private final SessionIssuer sessions;

	private final PasswordEncoder passwordEncoder;

	private final DomainEventPublisher events;

	private final Clock clock;

	/** Hash de referencia para que un correo inexistente tarde lo mismo que una contraseña errónea. */
	private final String dummyPasswordHash;

	AuthService(UserRepository users, RefreshTokenRepository refreshTokens, SessionIssuer sessions,
			PasswordEncoder passwordEncoder, DomainEventPublisher events, Clock clock) {
		this.users = users;
		this.refreshTokens = refreshTokens;
		this.sessions = sessions;
		this.passwordEncoder = passwordEncoder;
		this.events = events;
		this.clock = clock;
		this.dummyPasswordHash = passwordEncoder.encode("tasknexus-dummy-password");
	}

	@Transactional
	public AuthResult register(String name, String email, String password) {
		Email normalized = new Email(email);
		PasswordPolicy.check(password);
		if (users.existsByEmail(normalized)) {
			throw new ConflictException("user.email.taken", "Ya existe una cuenta con ese correo electrónico");
		}
		Instant now = clock.instant();
		User user = users.save(User.register(name, normalized, passwordEncoder.encode(password), now));
		events.publishFrom(user);
		return new AuthResult(UserView.from(user), sessions.start(user, now));
	}

	/**
	 * Correo inexistente, contraseña errónea y cuenta desactivada dan el mismo error, para no revelar
	 * qué correos están registrados.
	 */
	@Transactional
	public AuthResult login(String email, String password) {
		Optional<User> found = parseEmail(email).flatMap(users::findByEmail);
		boolean passwordMatches = passwordEncoder.matches(password == null ? "" : password,
				found.map(User::passwordHash).orElse(dummyPasswordHash));
		User user = found.filter(candidate -> passwordMatches && candidate.isEnabled())
			.orElseThrow(() -> new AuthenticationFailedException("auth.invalid-credentials",
					"El correo o la contraseña no son correctos"));
		return new AuthResult(UserView.from(user), sessions.start(user, clock.instant()));
	}

	/**
	 * Rota el refresh token: revoca el actual y emite uno nuevo de la misma sesión. Si llega un token
	 * ya revocado (alguien lo reutiliza, quizá robado), revoca la sesión entera.
	 * <p>
	 * {@code noRollbackFor}: esas revocaciones deben confirmarse aunque la petición falle.
	 */
	@Transactional(noRollbackFor = AuthenticationFailedException.class)
	public AuthResult refresh(String rawRefreshToken) {
		if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
			throw invalidRefreshToken();
		}
		Instant now = clock.instant();
		RefreshToken current = refreshTokens.findByTokenHash(SessionIssuer.hash(rawRefreshToken))
			.orElseThrow(AuthService::invalidRefreshToken);
		if (current.isRevoked()) {
			int revoked = refreshTokens.revokeFamily(current.familyId(), now);
			log.warn("Reutilización de un refresh token revocado (usuario {}, sesión {}): {} tokens revocados",
					current.userId(), current.familyId(), revoked);
			throw invalidRefreshToken();
		}
		if (current.isExpired(now) || !refreshTokens.revokeIfActive(current.id(), now)) {
			// Caducado, o rotado por otra petición simultánea con el mismo token.
			throw invalidRefreshToken();
		}
		User user = users.findById(current.userId()).filter(User::isEnabled).orElse(null);
		if (user == null) {
			refreshTokens.revokeFamily(current.familyId(), now);
			throw invalidRefreshToken();
		}
		return new AuthResult(UserView.from(user), sessions.rotate(current, user, now));
	}

	/** Cierra la sesión del refresh token. Es idempotente: un token desconocido no da error. */
	@Transactional
	public void logout(String rawRefreshToken) {
		if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
			return;
		}
		refreshTokens.findByTokenHash(SessionIssuer.hash(rawRefreshToken))
			.ifPresent(token -> refreshTokens.revokeFamily(token.familyId(), clock.instant()));
	}

	private static Optional<Email> parseEmail(String email) {
		try {
			return Optional.of(new Email(email));
		}
		catch (DomainException ex) {
			return Optional.empty();
		}
	}

	private static AuthenticationFailedException invalidRefreshToken() {
		return new AuthenticationFailedException("auth.refresh-token.invalid",
				"La sesión ha caducado. Inicia sesión de nuevo.");
	}

}

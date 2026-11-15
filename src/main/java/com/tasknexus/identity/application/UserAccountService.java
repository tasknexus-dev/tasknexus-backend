package com.tasknexus.identity.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.UserId;
import com.tasknexus.identity.domain.RefreshTokenRepository;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;
import com.tasknexus.shared.domain.DomainException;
import com.tasknexus.shared.domain.NotFoundException;

/** Casos de uso sobre la cuenta del usuario autenticado. */
@Service
public class UserAccountService {

	private final UserRepository users;

	private final RefreshTokenRepository refreshTokens;

	private final SessionIssuer sessions;

	private final PasswordEncoder passwordEncoder;

	private final Clock clock;

	UserAccountService(UserRepository users, RefreshTokenRepository refreshTokens, SessionIssuer sessions,
			PasswordEncoder passwordEncoder, Clock clock) {
		this.users = users;
		this.refreshTokens = refreshTokens;
		this.sessions = sessions;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public UserView me(UserId userId) {
		return UserView.from(load(userId));
	}

	@Transactional
	public UserView updateProfile(UserId userId, String name, String avatarUrl) {
		User user = load(userId);
		user.updateProfile(name, avatarUrl, clock.instant());
		return UserView.from(users.save(user));
	}

	/**
	 * Cambia la contraseña y cierra todas las sesiones abiertas (otros navegadores incluidos).
	 * Devuelve una sesión nueva para que el navegador actual siga conectado.
	 */
	@Transactional
	public AuthResult changePassword(UserId userId, String currentPassword, String newPassword) {
		User user = load(userId);
		if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.passwordHash())) {
			throw new DomainException("user.password.incorrect", "La contraseña actual no es correcta");
		}
		PasswordPolicy.check(newPassword);
		Instant now = clock.instant();
		user.changePasswordHash(passwordEncoder.encode(newPassword), now);
		users.save(user);
		refreshTokens.revokeAllOf(userId, now);
		return new AuthResult(UserView.from(user), sessions.start(user, now));
	}

	private User load(UserId userId) {
		return users.findById(userId)
			.filter(User::isEnabled)
			.orElseThrow(() -> new NotFoundException("user.not-found", "El usuario no existe"));
	}

}

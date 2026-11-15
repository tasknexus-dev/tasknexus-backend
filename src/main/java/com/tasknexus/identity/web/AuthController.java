package com.tasknexus.identity.web;

import java.net.URI;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tasknexus.identity.application.AuthResult;
import com.tasknexus.identity.application.AuthService;
import com.tasknexus.identity.web.IdentityDtos.AuthResponse;
import com.tasknexus.identity.web.IdentityDtos.LoginRequest;
import com.tasknexus.identity.web.IdentityDtos.RegisterRequest;
import com.tasknexus.shared.security.AuthenticationFailedException;

/** Registro, login, renovación de sesión y logout. Endpoints públicos (ver SecurityConfig). */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

	private final AuthService auth;

	private final RefreshCookie cookie;

	AuthController(AuthService auth, RefreshCookie cookie) {
		this.auth = auth;
		this.cookie = cookie;
	}

	@PostMapping("/register")
	ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
		AuthResult result = auth.register(request.name(), request.email(), request.password());
		return withSession(ResponseEntity.created(URI.create("/api/v1/users/me")), result);
	}

	@PostMapping("/login")
	ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
		return withSession(ResponseEntity.ok(), auth.login(request.email(), request.password()));
	}

	@PostMapping("/refresh")
	ResponseEntity<AuthResponse> refresh(@CookieValue(name = RefreshCookie.NAME, required = false) String token,
			HttpServletResponse response) {
		try {
			return withSession(ResponseEntity.ok(), auth.refresh(token));
		}
		catch (AuthenticationFailedException ex) {
			// La cookie ya no sirve: se borra y el manejador global responde 401.
			response.addHeader(HttpHeaders.SET_COOKIE, cookie.clear());
			throw ex;
		}
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(@CookieValue(name = RefreshCookie.NAME, required = false) String token) {
		auth.logout(token);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).header(HttpHeaders.SET_COOKIE, cookie.clear()).build();
	}

	private ResponseEntity<AuthResponse> withSession(ResponseEntity.BodyBuilder builder, AuthResult result) {
		return builder.header(HttpHeaders.SET_COOKIE, cookie.issue(result.tokens()))
			.body(AuthResponse.from(result));
	}

}

package com.tasknexus.identity.web;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.tasknexus.identity.UserSummary;
import com.tasknexus.identity.application.AccessTokenIssuer.AccessToken;
import com.tasknexus.identity.application.AuthResult;
import com.tasknexus.identity.application.UserView;

/** Cuerpos de petición y respuesta de la API de identity. */
final class IdentityDtos {

	private IdentityDtos() {
	}

	record RegisterRequest(
			@NotBlank(message = "El nombre es obligatorio") @Size(max = 100,
					message = "El nombre admite como máximo 100 caracteres") String name,
			@NotBlank(message = "El correo es obligatorio") @Email(message = "El correo no es válido") @Size(max = 255,
					message = "El correo admite como máximo 255 caracteres") String email,
			@NotBlank(message = "La contraseña es obligatoria") @Size(min = 8, max = 72,
					message = "La contraseña debe tener entre 8 y 72 caracteres") String password) {

		@Override
		public String toString() {
			return "RegisterRequest[name=" + name + ", email=" + email + "]";
		}
	}

	record LoginRequest(@NotBlank(message = "El correo es obligatorio") String email,
			@NotBlank(message = "La contraseña es obligatoria") String password) {

		@Override
		public String toString() {
			return "LoginRequest[email=" + email + "]";
		}
	}

	record UpdateProfileRequest(
			@NotBlank(message = "El nombre es obligatorio") @Size(max = 100,
					message = "El nombre admite como máximo 100 caracteres") String name,
			@Size(max = 500, message = "La URL del avatar admite como máximo 500 caracteres") String avatarUrl) {
	}

	record ChangePasswordRequest(@NotBlank(message = "La contraseña actual es obligatoria") String currentPassword,
			@NotBlank(message = "La contraseña nueva es obligatoria") @Size(min = 8, max = 72,
					message = "La contraseña debe tener entre 8 y 72 caracteres") String newPassword) {

		@Override
		public String toString() {
			return "ChangePasswordRequest[***]";
		}
	}

	record UserResponse(UUID id, String name, String email, String avatarUrl, Instant createdAt) {

		static UserResponse from(UserView user) {
			return new UserResponse(user.id().value(), user.name(), user.email(), user.avatarUrl(), user.createdAt());
		}
	}

	/** El refresh token no aparece aquí: viaja solo en la cookie {@code httpOnly}. */
	record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

		static AuthResponse from(AuthResult result) {
			AccessToken token = result.tokens().accessToken();
			long expiresIn = Duration.between(token.issuedAt(), token.expiresAt()).toSeconds();
			return new AuthResponse(token.value(), "Bearer", expiresIn, UserResponse.from(result.user()));
		}
	}

	record UserSummaryResponse(UUID id, String name, String email, String avatarUrl) {

		static UserSummaryResponse from(UserSummary user) {
			return new UserSummaryResponse(user.id().value(), user.name(), user.email(), user.avatarUrl());
		}
	}

}

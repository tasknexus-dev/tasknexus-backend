package com.tasknexus.identity.web;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tasknexus.identity.CurrentUser;
import com.tasknexus.identity.UserDirectory;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.application.AuthResult;
import com.tasknexus.identity.application.UserAccountService;
import com.tasknexus.identity.web.IdentityDtos.AuthResponse;
import com.tasknexus.identity.web.IdentityDtos.ChangePasswordRequest;
import com.tasknexus.identity.web.IdentityDtos.UpdateProfileRequest;
import com.tasknexus.identity.web.IdentityDtos.UserSummaryResponse;
import com.tasknexus.identity.web.IdentityDtos.UserResponse;

/** Cuenta del usuario autenticado y búsqueda de usuarios. */
@RestController
@RequestMapping("/api/v1/users")
class UserController {

	private static final int SEARCH_LIMIT = 10;

	private final UserAccountService accounts;

	private final RefreshCookie cookie;

	private final UserDirectory directory;

	UserController(UserAccountService accounts, RefreshCookie cookie, UserDirectory directory) {
		this.accounts = accounts;
		this.cookie = cookie;
		this.directory = directory;
	}

	/** Para elegir a quién añadir a un proyecto. Exige al menos 2 caracteres y devuelve hasta 10 usuarios. */
	@GetMapping
	List<UserSummaryResponse> search(@RequestParam(name = "search", defaultValue = "") String search) {
		return directory.search(search, SEARCH_LIMIT).stream().map(UserSummaryResponse::from).toList();
	}

	@GetMapping("/me")
	UserResponse me(@CurrentUser UserId me) {
		return UserResponse.from(accounts.me(me));
	}

	@PutMapping("/me")
	UserResponse updateProfile(@CurrentUser UserId me, @Valid @RequestBody UpdateProfileRequest request) {
		return UserResponse.from(accounts.updateProfile(me, request.name(), request.avatarUrl()));
	}

	/** Cierra las demás sesiones y devuelve una nueva para este navegador. */
	@PutMapping("/me/password")
	ResponseEntity<AuthResponse> changePassword(@CurrentUser UserId me,
			@Valid @RequestBody ChangePasswordRequest request) {
		AuthResult result = accounts.changePassword(me, request.currentPassword(), request.newPassword());
		return ResponseEntity.ok()
			.header(HttpHeaders.SET_COOKIE, cookie.issue(result.tokens()))
			.body(AuthResponse.from(result));
	}

}

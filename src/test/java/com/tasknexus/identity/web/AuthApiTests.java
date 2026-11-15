package com.tasknexus.identity.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.tasknexus.TestcontainersConfiguration;
import com.tasknexus.identity.events.UserRegistered;

/**
 * Flujo completo de autenticación contra PostgreSQL real. Cada prueba usa un correo distinto, así
 * que no hace falta limpiar la base de datos.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class AuthApiTests {

	private static final String PASSWORD = "secreto-123";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ApplicationEvents events;

	/** Sesión de un usuario recién registrado. */
	private record Session(String email, String accessToken, Cookie refreshCookie) {
	}

	private static String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}

	private ResultActions postJson(String url, String json) throws Exception {
		return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions register(String name, String email, String password) throws Exception {
		return postJson("/api/v1/auth/register", """
				{"name": "%s", "email": "%s", "password": "%s"}""".formatted(name, email, password));
	}

	private ResultActions login(String email, String password) throws Exception {
		return postJson("/api/v1/auth/login", """
				{"email": "%s", "password": "%s"}""".formatted(email, password));
	}

	private ResultActions refresh(Cookie cookie) throws Exception {
		return mvc.perform(post("/api/v1/auth/refresh").cookie(cookie));
	}

	private Session newSession() throws Exception {
		String email = uniqueEmail();
		return session(email, register("Ana", email, PASSWORD).andExpect(status().isCreated()).andReturn().getResponse());
	}

	private static Session session(String email, MockHttpServletResponse response) throws Exception {
		String token = JsonPath.read(response.getContentAsString(), "$.accessToken");
		return new Session(email, token, response.getCookie(RefreshCookie.NAME));
	}

	private static Cookie refreshCookie(ResultActions result) {
		return result.andReturn().getResponse().getCookie(RefreshCookie.NAME);
	}

	@Nested
	class Register {

		@Test
		void createsTheAccountAndOpensASession() throws Exception {
			String email = uniqueEmail();

			MockHttpServletResponse response = register("  Ana López ", email.toUpperCase(), PASSWORD)
				.andExpect(status().isCreated())
				.andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/users/me"))
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresIn").value(900))
				.andExpect(jsonPath("$.user.name").value("Ana López"))
				.andExpect(jsonPath("$.user.email").value(email))
				.andExpect(jsonPath("$.user.passwordHash").doesNotExist())
				.andExpect(jsonPath("$.refreshToken").doesNotExist())
				.andReturn()
				.getResponse();

			assertThat((String) JsonPath.read(response.getContentAsString(), "$.accessToken")).isNotBlank();
			Cookie cookie = response.getCookie(RefreshCookie.NAME);
			assertThat(cookie).isNotNull();
			assertThat(cookie.isHttpOnly()).isTrue();
			assertThat(cookie.getSecure()).isTrue();
			assertThat(cookie.getPath()).isEqualTo("/api/v1/auth");
			assertThat(cookie.getMaxAge()).isEqualTo(14 * 24 * 3600);
			assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("SameSite=Strict");
			assertThat(events.stream(UserRegistered.class)).anyMatch(event -> event.email().equals(email));
		}

		@Test
		void rejectsATakenEmailIgnoringCase() throws Exception {
			String email = uniqueEmail();
			register("Ana", email, PASSWORD).andExpect(status().isCreated());

			register("Otra Ana", email.toUpperCase(), PASSWORD).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("user.email.taken"));
		}

		@Test
		void reportsEachInvalidField() throws Exception {
			register("", "no-es-un-correo", "corta").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("validation.failed"))
				.andExpect(jsonPath("$.errors.length()").value(3))
				.andExpect(jsonPath("$.errors[?(@.field == 'password')].message")
					.value("La contraseña debe tener entre 8 y 72 caracteres"));
		}

	}

	@Nested
	class Login {

		@Test
		void opensANewSession() throws Exception {
			Session registered = newSession();

			login(registered.email().toUpperCase(), PASSWORD).andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.user.email").value(registered.email()));
		}

		@Test
		void wrongPasswordAndUnknownEmailGiveTheSameError() throws Exception {
			Session registered = newSession();

			login(registered.email(), "otra-clave-999").andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("auth.invalid-credentials"));
			login(uniqueEmail(), PASSWORD).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("auth.invalid-credentials"));
			login("no-es-un-correo", PASSWORD).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("auth.invalid-credentials"));
		}

	}

	@Nested
	class AccessToken {

		@Test
		void givesAccessToTheCurrentUser() throws Exception {
			Session session = newSession();

			mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(session.email()))
				.andExpect(jsonPath("$.name").value("Ana"));
		}

		@Test
		void isRequired() throws Exception {
			mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
		}

		@Test
		void mustHaveAValidSignature() throws Exception {
			Session session = newSession();
			String[] parts = session.accessToken().split("\\.");
			String tampered = parts[0] + "." + parts[1] + "." + new StringBuilder(parts[2]).reverse();

			mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
				.andExpect(status().isUnauthorized());
		}

	}

	@Nested
	class Refresh {

		@Test
		void rotatesTheRefreshToken() throws Exception {
			Session session = newSession();

			ResultActions result = refresh(session.refreshCookie()).andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.user.email").value(session.email()));

			Cookie rotated = refreshCookie(result);
			assertThat(rotated.getValue()).isNotBlank().isNotEqualTo(session.refreshCookie().getValue());
			refresh(rotated).andExpect(status().isOk());
		}

		@Test
		void reusingARotatedTokenRevokesTheWholeSession() throws Exception {
			Session session = newSession();
			Cookie rotated = refreshCookie(refresh(session.refreshCookie()).andExpect(status().isOk()));

			// Alguien presenta el token antiguo: se rechaza y se borra la cookie…
			MockHttpServletResponse reuse = refresh(session.refreshCookie()).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("auth.refresh-token.invalid"))
				.andReturn()
				.getResponse();
			assertThat(reuse.getCookie(RefreshCookie.NAME).getMaxAge()).isZero();

			// …y el token legítimo más reciente también queda revocado.
			refresh(rotated).andExpect(status().isUnauthorized());
		}

		@Test
		void failsWithoutCookieOrWithAnUnknownToken() throws Exception {
			mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
			refresh(new Cookie(RefreshCookie.NAME, "desconocido")).andExpect(status().isUnauthorized());
		}

	}

	@Nested
	class Logout {

		@Test
		void revokesTheSessionAndClearsTheCookie() throws Exception {
			Session session = newSession();

			MockHttpServletResponse response = mvc.perform(post("/api/v1/auth/logout").cookie(session.refreshCookie()))
				.andExpect(status().isNoContent())
				.andReturn()
				.getResponse();

			assertThat(response.getCookie(RefreshCookie.NAME).getMaxAge()).isZero();
			refresh(session.refreshCookie()).andExpect(status().isUnauthorized());
		}

		@Test
		void isIdempotentWithoutCookie() throws Exception {
			mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isNoContent());
		}

	}

	@Nested
	class Account {

		@Test
		void updatesTheProfile() throws Exception {
			Session session = newSession();

			mvc.perform(put("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "Ana María", "avatarUrl": "https://example.com/ana.png"}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Ana María"))
				.andExpect(jsonPath("$.avatarUrl").value("https://example.com/ana.png"));
		}

		@Test
		void changingThePasswordClosesOtherSessions() throws Exception {
			Session session = newSession();
			Cookie otherBrowser = refreshCookie(login(session.email(), PASSWORD).andExpect(status().isOk()));

			mvc.perform(put("/api/v1/users/me/password")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"currentPassword": "incorrecta", "newPassword": "nueva-clave-456"}"""))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("user.password.incorrect"));

			Cookie renewed = refreshCookie(mvc
				.perform(put("/api/v1/users/me/password")
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
							{"currentPassword": "%s", "newPassword": "nueva-clave-456"}""".formatted(PASSWORD)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty()));

			refresh(otherBrowser).andExpect(status().isUnauthorized());
			refresh(session.refreshCookie()).andExpect(status().isUnauthorized());
			refresh(renewed).andExpect(status().isOk());
			login(session.email(), PASSWORD).andExpect(status().isUnauthorized());
			login(session.email(), "nueva-clave-456").andExpect(status().isOk());
		}

	}

}

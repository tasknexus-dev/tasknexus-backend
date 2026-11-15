package com.tasknexus;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Registra usuarios de prueba por la API y prepara peticiones autenticadas con su token. */
public final class TestUsers {

	public static final String PASSWORD = "secreto-123";

	private TestUsers() {
	}

	public record TestUser(UUID id, String name, String email, String accessToken) {

		/** Añade la cabecera {@code Authorization: Bearer …} a la petición. */
		public MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request) {
			return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
		}
	}

	/** Usuario nuevo con un correo único, para que las pruebas no dependan unas de otras. */
	public static TestUser register(MockMvc mvc, String name) throws Exception {
		String email = "user-" + UUID.randomUUID() + "@example.com";
		String body = mvc
			.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
					{"name": "%s", "email": "%s", "password": "%s"}""".formatted(name, email, PASSWORD)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		UUID id = UUID.fromString(JsonPath.read(body, "$.user.id"));
		return new TestUser(id, name, email, JsonPath.read(body, "$.accessToken"));
	}

}

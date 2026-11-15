package com.tasknexus.work.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.tasknexus.TestUsers;
import com.tasknexus.TestUsers.TestUser;
import com.tasknexus.TestcontainersConfiguration;
import com.tasknexus.work.events.CommentAdded;

/** Comentarios y sus permisos contra PostgreSQL real. Cada prueba crea su propio proyecto y tarea. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class CommentApiTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ApplicationEvents events;

	private TestUser owner;

	private String projectId;

	private String taskId;

	@BeforeEach
	void createProjectAndTask() throws Exception {
		owner = TestUsers.register(mvc, "Olga");
		String key = "C" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
		projectId = JsonPath.read(json(send(owner, post("/api/v1/projects"), """
				{"key": "%s", "name": "Comentarios"}""".formatted(key)).andExpect(status().isCreated())), "$.id");
		taskId = JsonPath.read(json(send(owner, post("/api/v1/projects/{id}/tasks", projectId), """
				{"title": "Revisar el diseño"}""").andExpect(status().isCreated())), "$.id");
	}

	// ---- utilidades -------------------------------------------------------------------------

	private ResultActions send(TestUser user, MockHttpServletRequestBuilder request) throws Exception {
		return mvc.perform(user.auth(request));
	}

	private ResultActions send(TestUser user, MockHttpServletRequestBuilder request, String json) throws Exception {
		return send(user, request.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private static String json(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

	private TestUser member(String role) throws Exception {
		TestUser user = TestUsers.register(mvc, "Usuario " + role);
		send(owner, post("/api/v1/projects/{id}/members", projectId), """
				{"userId": "%s", "role": "%s"}""".formatted(user.id(), role)).andExpect(status().isCreated());
		return user;
	}

	private ResultActions comment(TestUser user, String content) throws Exception {
		return send(user, post("/api/v1/tasks/{id}/comments", taskId), """
				{"content": "%s"}""".formatted(content));
	}

	/** Publica un comentario y devuelve su ID. */
	private String commented(TestUser user, String content) throws Exception {
		return JsonPath.read(json(comment(user, content).andExpect(status().isCreated())), "$.id");
	}

	private ResultActions edit(TestUser user, String commentId, String content, long version) throws Exception {
		return send(user, put("/api/v1/comments/{id}", commentId), """
				{"content": "%s", "version": %d}""".formatted(content, version));
	}

	// ---- pruebas -----------------------------------------------------------------------------

	@Test
	void membersCommentAndEveryoneInTheProjectReadsThem() throws Exception {
		TestUser member = member("MEMBER");
		TestUser viewer = member("VIEWER");

		comment(member, "  Falta el estado de error  ").andExpect(status().isCreated())
			.andExpect(jsonPath("$.content").value("Falta el estado de error"))
			.andExpect(jsonPath("$.author.name").value("Usuario MEMBER"))
			.andExpect(jsonPath("$.edited").value(false))
			.andExpect(jsonPath("$.canEdit").value(true))
			.andExpect(jsonPath("$.canDelete").value(true));
		commented(owner, "Lo miro mañana");

		send(viewer, get("/api/v1/tasks/{id}/comments", taskId)).andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(jsonPath("$[0].content").value("Falta el estado de error"))
			.andExpect(jsonPath("$[1].content").value("Lo miro mañana"))
			.andExpect(jsonPath("$[0].canEdit").value(false))
			.andExpect(jsonPath("$[0].canDelete").value(false))
			.andExpect(jsonPath("$[1].canEdit").value(false));
		send(owner, get("/api/v1/tasks/{id}/comments", taskId))
			.andExpect(jsonPath("$[0].canEdit").value(false))
			.andExpect(jsonPath("$[0].canDelete").value(true))
			.andExpect(jsonPath("$[1].canEdit").value(true))
			.andExpect(jsonPath("$[1].canDelete").value(true));

		assertThat(events.stream(CommentAdded.class)).hasSize(2);
	}

	@Test
	void viewersCannotCommentAndStrangersDoNotSeeTheTask() throws Exception {
		TestUser viewer = member("VIEWER");
		TestUser stranger = TestUsers.register(mvc, "Ajena");

		comment(viewer, "Hola").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("project.forbidden"));
		comment(stranger, "Hola").andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("task.not-found"));
		send(stranger, get("/api/v1/tasks/{id}/comments", taskId)).andExpect(status().isNotFound());
	}

	@Test
	void rejectsEmptyOrTooLongComments() throws Exception {
		comment(owner, "   ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("validation.failed"))
			.andExpect(jsonPath("$.errors[0].field").value("content"));
		comment(owner, "x".repeat(5001)).andExpect(status().isBadRequest());
	}

	@Test
	void onlyTheAuthorEditsWithTheCurrentVersion() throws Exception {
		TestUser member = member("MEMBER");
		String commentId = commented(member, "Primera versión");

		edit(member, commentId, "Segunda versión", 0).andExpect(status().isOk())
			.andExpect(jsonPath("$.content").value("Segunda versión"))
			.andExpect(jsonPath("$.edited").value(true))
			.andExpect(jsonPath("$.version").value(1));
		edit(member, commentId, "Con versión vieja", 0).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("concurrency.conflict"));
		edit(owner, commentId, "Lo cambio yo", 1).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("comment.not-author"));
	}

	@Test
	void theAuthorOrAnAdminDeletesComments() throws Exception {
		TestUser member = member("MEMBER");
		TestUser other = member("MEMBER");
		TestUser admin = member("ADMIN");
		String first = commented(member, "Uno");
		String second = commented(member, "Dos");

		send(other, delete("/api/v1/comments/{id}", first)).andExpect(status().isForbidden());
		send(member, delete("/api/v1/comments/{id}", first)).andExpect(status().isNoContent());
		send(admin, delete("/api/v1/comments/{id}", second)).andExpect(status().isNoContent());
		send(member, delete("/api/v1/comments/{id}", second)).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("comment.not-found"));

		send(owner, get("/api/v1/tasks/{id}/comments", taskId)).andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void archivedProjectsDoNotAcceptComments() throws Exception {
		String commentId = commented(owner, "Antes de archivar");
		send(owner, patch("/api/v1/projects/{id}/archive", projectId)).andExpect(status().isOk());

		comment(owner, "Después").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value("project.archived"));
		edit(owner, commentId, "Cambio", 0).andExpect(status().isUnprocessableContent());
		send(owner, delete("/api/v1/comments/{id}", commentId)).andExpect(status().isUnprocessableContent());
		send(owner, get("/api/v1/tasks/{id}/comments", taskId)).andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].canEdit").value(false))
			.andExpect(jsonPath("$[0].canDelete").value(false));
	}

	@Test
	void deletingTheTaskDeletesItsComments() throws Exception {
		String commentId = commented(owner, "Se irá con la tarea");

		send(owner, delete("/api/v1/tasks/{id}", taskId)).andExpect(status().isNoContent());

		send(owner, delete("/api/v1/comments/{id}", commentId)).andExpect(status().isNotFound());
		send(owner, get("/api/v1/tasks/{id}/comments", taskId)).andExpect(status().isNotFound());
	}

}

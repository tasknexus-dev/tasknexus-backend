package com.tasknexus.analytics.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.tasknexus.TestUsers;
import com.tasknexus.TestUsers.TestUser;
import com.tasknexus.TestcontainersConfiguration;

/**
 * Historial de actividad de extremo a extremo: las acciones por la API publican eventos, los listeners
 * de analytics (asíncronos) los registran y el endpoint los devuelve. Por ser asíncrono, las
 * comprobaciones esperan con Awaitility a que aparezcan las entradas.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ActivityApiTests {

	private static final Duration TIMEOUT = Duration.ofSeconds(10);

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcClient jdbc;

	private TestUser owner;

	private String projectId;

	private String projectKey;

	@BeforeEach
	void createProject() throws Exception {
		owner = TestUsers.register(mvc, "Olga");
		projectKey = "A" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
		projectId = JsonPath.read(json(send(owner, post("/api/v1/projects"), """
				{"key": "%s", "name": "Actividad"}""".formatted(projectKey)).andExpect(status().isCreated())), "$.id");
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

	private String task(String title) throws Exception {
		return JsonPath.read(json(send(owner, post("/api/v1/projects/{id}/tasks", projectId), """
				{"title": "%s"}""".formatted(title)).andExpect(status().isCreated())), "$.id");
	}

	private String activity(TestUser viewer, String query) throws Exception {
		return json(send(viewer, get("/api/v1/projects/{id}/activity" + query, projectId))
			.andExpect(status().isOk()));
	}

	/** Espera a que el historial tenga {@code count} entradas y lo devuelve (lo más reciente primero). */
	private String awaitActivity(int count, String query) {
		return await().atMost(TIMEOUT).until(() -> activity(owner, query),
				body -> ((Number) JsonPath.read(body, "$.totalItems")).intValue() >= count);
	}

	private static List<String> actions(String body) {
		return JsonPath.read(body, "$.items[*].action");
	}

	// ---- pruebas -----------------------------------------------------------------------------

	@Test
	void recordsWhatHappensInTheProjectNewestFirst() throws Exception {
		TestUser member = member("MEMBER");
		String taskId = task("Diseñar el login");
		send(owner, post("/api/v1/projects/{id}/tasks", projectId), """
				{"title": "Con responsable", "assigneeId": "%s"}""".formatted(member.id()))
			.andExpect(status().isCreated());
		send(member, patch("/api/v1/tasks/{id}/move", taskId), """
				{"status": "IN_REVIEW", "previousTaskId": null, "nextTaskId": null, "version": 0}""")
			.andExpect(status().isOk());
		send(member, post("/api/v1/tasks/{id}/comments", taskId), """
				{"content": "Listo para revisar"}""").andExpect(status().isCreated());
		send(owner, delete("/api/v1/tasks/{id}", taskId)).andExpect(status().isNoContent());

		String body = awaitActivity(8, "");

		// Con el mismo instante, el orden entre dos entradas no está garantizado: se compara como conjunto.
		assertThat(actions(body)).containsExactlyInAnyOrder("TASK_DELETED", "COMMENT_ADDED", "TASK_MOVED",
				"TASK_ASSIGNED", "TASK_CREATED", "TASK_CREATED", "MEMBER_ADDED", "PROJECT_CREATED");
		assertThat(actions(body).getFirst()).isEqualTo("TASK_DELETED");
		assertThat(actions(body).getLast()).isEqualTo("PROJECT_CREATED");

		Map<String, Object> moved = entry(body, "TASK_MOVED");
		assertThat(moved).containsEntry("from", "TODO").containsEntry("to", "IN_REVIEW");
		assertThat(path(moved, "actor", "name")).isEqualTo("Usuario MEMBER");
		assertThat(path(moved, "task", "key")).isEqualTo(projectKey + "-1");
		assertThat(path(moved, "task", "title")).isEqualTo("Diseñar el login");

		Map<String, Object> added = entry(body, "MEMBER_ADDED");
		assertThat(added).containsEntry("to", "MEMBER");
		assertThat(path(added, "subject", "name")).isEqualTo("Usuario MEMBER");
		assertThat(path(entry(body, "TASK_ASSIGNED"), "subject", "id")).isEqualTo(member.id().toString());
		assertThat(path(entry(body, "TASK_DELETED"), "task", "title")).isEqualTo("Diseñar el login");
	}

	@Test
	void filtersByTaskAndPaginates() throws Exception {
		String first = task("Primera");
		task("Segunda");
		send(owner, patch("/api/v1/tasks/{id}/move", first), """
				{"status": "DONE", "previousTaskId": null, "nextTaskId": null, "version": 0}""")
			.andExpect(status().isOk());

		String onlyFirst = awaitActivity(2, "?taskId=" + first);
		assertThat(actions(onlyFirst)).containsExactly("TASK_MOVED", "TASK_CREATED");

		awaitActivity(4, "");
		String page = activity(owner, "?page=1&size=3");
		assertThat(actions(page)).containsExactly("PROJECT_CREATED");
		assertThat((Integer) JsonPath.read(page, "$.totalPages")).isEqualTo(2);
	}

	@Test
	void membersReadTheHistoryAndStrangersGetNotFound() throws Exception {
		TestUser viewer = member("VIEWER");
		TestUser stranger = TestUsers.register(mvc, "Ajena");
		awaitActivity(2, "");

		assertThat(actions(activity(viewer, ""))).containsExactly("MEMBER_ADDED", "PROJECT_CREATED");
		send(stranger, get("/api/v1/projects/{id}/activity", projectId)).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("project.not-found"));
		send(owner, get("/api/v1/projects/{id}/activity?size=500", projectId)).andExpect(status().isBadRequest());
	}

	@Test
	void deletingTheProjectDeletesItsHistory() throws Exception {
		member("ADMIN");
		awaitActivity(2, "");

		send(owner, delete("/api/v1/projects/{id}", projectId)).andExpect(status().isNoContent());

		assertThat(jdbc.sql("SELECT count(*) FROM activity_log WHERE project_id = CAST(:id AS uuid)")
			.param("id", projectId)
			.query(Long.class)
			.single()).isZero();
	}

	@Test
	void processedEventsLeaveNoPendingPublications() throws Exception {
		task("Algo que registrar");
		awaitActivity(2, "");

		await().atMost(TIMEOUT)
			.until(() -> jdbc.sql("SELECT count(*) FROM event_publication WHERE completion_date IS NULL")
				.query(Long.class)
				.single(), pending -> pending == 0);
	}

	private static Map<String, Object> entry(String body, String action) {
		List<Map<String, Object>> matches = JsonPath.read(body, "$.items[?(@.action == '%s')]".formatted(action));
		return matches.getFirst();
	}

	@SuppressWarnings("unchecked")
	private static Object path(Map<String, Object> entry, String object, String field) {
		return ((Map<String, Object>) entry.get(object)).get(field);
	}

}

package com.tasknexus.work.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
import com.tasknexus.work.events.TaskAssigned;
import com.tasknexus.work.events.TaskCompleted;
import com.tasknexus.work.events.TaskCreated;

/** Tareas, tablero y permisos contra PostgreSQL real. Cada prueba crea su propio proyecto. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class TaskApiTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ApplicationEvents events;

	private TestUser owner;

	private String projectId;

	private String projectKey;

	@BeforeEach
	void createProject() throws Exception {
		owner = TestUsers.register(mvc, "Olga");
		projectKey = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
		String body = send(owner, post("/api/v1/projects"), """
				{"key": "%s", "name": "Tareas"}""".formatted(projectKey)).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		projectId = JsonPath.read(body, "$.id");
	}

	// ---- utilidades -------------------------------------------------------------------------

	private ResultActions send(TestUser user, MockHttpServletRequestBuilder request) throws Exception {
		return mvc.perform(user.auth(request));
	}

	private ResultActions send(TestUser user, MockHttpServletRequestBuilder request, String json) throws Exception {
		return send(user, request.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private TestUser member(String role) throws Exception {
		TestUser user = TestUsers.register(mvc, "Usuario " + role);
		send(owner, post("/api/v1/projects/{id}/members", projectId), """
				{"userId": "%s", "role": "%s"}""".formatted(user.id(), role)).andExpect(status().isCreated());
		return user;
	}

	private ResultActions createTask(TestUser user, String json) throws Exception {
		return send(user, post("/api/v1/projects/{id}/tasks", projectId), json);
	}

	/** Crea una tarea y devuelve su ID. */
	private String task(TestUser user, String title) throws Exception {
		return JsonPath.read(createTask(user, """
				{"title": "%s"}""".formatted(title)).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(), "$.id");
	}

	private String json(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

	private long version(String taskId) throws Exception {
		return ((Number) JsonPath.read(json(send(owner, get("/api/v1/tasks/{id}", taskId))), "$.version"))
			.longValue();
	}

	private ResultActions move(TestUser user, String taskId, String status, String previous, String next,
			long version) throws Exception {
		return send(user, patch("/api/v1/tasks/{id}/move", taskId), """
				{"status": "%s", "previousTaskId": %s, "nextTaskId": %s, "version": %d}""".formatted(status,
				previous == null ? "null" : "\"" + previous + "\"", next == null ? "null" : "\"" + next + "\"",
				version));
	}

	private ResultActions move(String taskId, String status, String previous, String next) throws Exception {
		return move(owner, taskId, status, previous, next, version(taskId));
	}

	/** IDs de las tarjetas de una columna, en orden. */
	private List<String> column(String status) throws Exception {
		return JsonPath.read(json(send(owner, get("/api/v1/projects/{id}/board", projectId))),
				"$.columns[?(@.status == '%s')].tasks[*].id".formatted(status));
	}

	// ---- pruebas -----------------------------------------------------------------------------

	@Nested
	class Create {

		@Test
		void createsNumberedTasksAtTheEndOfTodo() throws Exception {
			TestUser assignee = member("MEMBER");

			createTask(owner, """
					{"title": "  Diseñar el login ", "description": "Con validación",
					 "priority": "HIGH", "dueDate": "2026-12-01", "assigneeId": "%s"}""".formatted(assignee.id()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.key").value(projectKey + "-1"))
				.andExpect(jsonPath("$.title").value("Diseñar el login"))
				.andExpect(jsonPath("$.status").value("TODO"))
				.andExpect(jsonPath("$.priority").value("HIGH"))
				.andExpect(jsonPath("$.dueDate").value("2026-12-01"))
				.andExpect(jsonPath("$.assignee.name").value("Usuario MEMBER"))
				.andExpect(jsonPath("$.reporter.id").value(owner.id().toString()))
				.andExpect(jsonPath("$.canEdit").value(true))
				.andExpect(jsonPath("$.canDelete").value(true));
			createTask(owner, """
					{"title": "Segunda"}""").andExpect(jsonPath("$.key").value(projectKey + "-2"))
				.andExpect(jsonPath("$.priority").value("MEDIUM"))
				.andExpect(jsonPath("$.assignee").doesNotExist());

			assertThat(events.stream(TaskCreated.class).filter(e -> e.projectId().toString().equals(projectId)))
				.hasSize(2);
			assertThat(events.stream(TaskAssigned.class)).anyMatch(e -> e.newAssigneeId().value().equals(assignee.id()));
			assertThat(column("TODO")).hasSize(2);
		}

		@Test
		void theAssigneeMustBeAMember() throws Exception {
			TestUser stranger = TestUsers.register(mvc, "Ajeno");

			createTask(owner, """
					{"title": "Tarea", "assigneeId": "%s"}""".formatted(stranger.id()))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("task.assignee.not-member"));
		}

		@Test
		void validatesTheRequest() throws Exception {
			createTask(owner, """
					{"title": " ", "priority": "URGENTE"}""").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
			createTask(owner, """
					{"title": ""}""").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("title"));
		}

		@Test
		void viewersCannotCreateAndStrangersDoNotSeeTheProject() throws Exception {
			createTask(member("VIEWER"), """
					{"title": "Tarea"}""").andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("project.forbidden"));
			createTask(TestUsers.register(mvc, "Ajeno"), """
					{"title": "Tarea"}""").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("project.not-found"));
		}

		@Test
		void anArchivedProjectDoesNotAcceptTasks() throws Exception {
			String taskId = task(owner, "Antes de archivar");
			send(owner, patch("/api/v1/projects/{id}/archive", projectId)).andExpect(status().isOk());

			createTask(owner, """
					{"title": "Tarea"}""").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("project.archived"));
			move(taskId, "DONE", null, null).andExpect(status().isUnprocessableContent());
			send(owner, get("/api/v1/tasks/{id}", taskId)).andExpect(status().isOk())
				.andExpect(jsonPath("$.canEdit").value(false));
		}

	}

	@Nested
	class Board {

		@Test
		void alwaysReturnsTheFourColumnsInOrder() throws Exception {
			task(owner, "Una");

			send(owner, get("/api/v1/projects/{id}/board", projectId)).andExpect(status().isOk())
				.andExpect(jsonPath("$.projectKey").value(projectKey))
				.andExpect(jsonPath("$.columns[*].status").value(
						org.hamcrest.Matchers.contains("TODO", "IN_PROGRESS", "IN_REVIEW", "DONE")))
				.andExpect(jsonPath("$.columns[0].tasks[0].title").value("Una"))
				.andExpect(jsonPath("$.columns[1].tasks.length()").value(0));
		}

		@Test
		void strangersGetNotFound() throws Exception {
			send(TestUsers.register(mvc, "Ajeno"), get("/api/v1/projects/{id}/board", projectId))
				.andExpect(status().isNotFound());
		}

	}

	@Nested
	class Move {

		@Test
		void movesBetweenColumnsAndReordersWithinOne() throws Exception {
			String a = task(owner, "A");
			String b = task(owner, "B");
			String c = task(owner, "C");

			move(a, "IN_PROGRESS", null, null).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_PROGRESS"));
			move(b, "IN_PROGRESS", null, a).andExpect(status().isOk());
			move(c, "IN_PROGRESS", b, a).andExpect(status().isOk());

			assertThat(column("TODO")).isEmpty();
			assertThat(column("IN_PROGRESS")).containsExactly(b, c, a);

			move(a, "IN_PROGRESS", null, b).andExpect(status().isOk());
			assertThat(column("IN_PROGRESS")).containsExactly(a, b, c);

			// Sin vecinas: al final de la columna.
			move(a, "IN_PROGRESS", null, null).andExpect(status().isOk());
			assertThat(column("IN_PROGRESS")).containsExactly(b, c, a);
		}

		@Test
		void movingToDoneCompletesTheTask() throws Exception {
			String a = task(owner, "A");

			move(member("MEMBER"), a, "DONE", null, null, version(a)).andExpect(status().isOk());

			send(owner, get("/api/v1/tasks/{id}", a)).andExpect(jsonPath("$.status").value("DONE"))
				.andExpect(jsonPath("$.completedAt").isNotEmpty());
			assertThat(events.stream(TaskCompleted.class)).anyMatch(e -> e.taskId().toString().equals(a));

			move(a, "TODO", null, null).andExpect(status().isOk());
			send(owner, get("/api/v1/tasks/{id}", a)).andExpect(jsonPath("$.completedAt").doesNotExist());
		}

		@Test
		void rejectsAStaleVersion() throws Exception {
			String a = task(owner, "A");
			long stale = version(a);
			move(a, "IN_REVIEW", null, null).andExpect(status().isOk());

			move(owner, a, "DONE", null, null, stale).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("concurrency.conflict"));
		}

		@Test
		void rejectsNeighboursThatAreNoLongerThere() throws Exception {
			String a = task(owner, "A");
			String b = task(owner, "B");

			// El cliente cree que B está en IN_PROGRESS, pero sigue en TODO.
			move(a, "IN_PROGRESS", b, null).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("task.board.outdated"));
			// Vecinas en orden invertido.
			String c = task(owner, "C");
			move(c, "TODO", b, a).andExpect(status().isConflict());
		}

		@Test
		void viewersCannotMove() throws Exception {
			String a = task(owner, "A");

			move(member("VIEWER"), a, "DONE", null, null, version(a)).andExpect(status().isForbidden());
		}

		@Test
		void renumbersTheColumnWhenThereIsNoRoomLeftBetweenTwoCards() throws Exception {
			String first = task(owner, "Primera");
			String x = task(owner, "X");
			String y = task(owner, "Y");

			// Cada movimiento coloca una tarjeta entre «Primera» y la otra: el hueco se divide por 2.
			for (int i = 0; i < 70; i++) {
				String moving = i % 2 == 0 ? y : x;
				String other = i % 2 == 0 ? x : y;
				move(moving, "TODO", first, other).andExpect(status().isOk());
			}

			List<String> order = column("TODO");
			assertThat(order).hasSize(3).first().isEqualTo(first);
			List<String> positions = JsonPath.read(json(send(owner, get("/api/v1/projects/{id}/board", projectId))),
					"$.columns[0].tasks[*].position");
			assertThat(positions).doesNotHaveDuplicates();
		}

	}

	@Nested
	class UpdateAndDelete {

		@Test
		void updatesAllFieldsWithTheCurrentVersion() throws Exception {
			String a = task(owner, "A");
			TestUser assignee = member("ADMIN");

			send(owner, put("/api/v1/tasks/{id}", a), """
					{"title": "A editada", "description": "Detalle", "priority": "CRITICAL",
					 "dueDate": "2026-12-24", "assigneeId": "%s", "version": %d}""".formatted(assignee.id(), version(a)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("A editada"))
				.andExpect(jsonPath("$.description").value("Detalle"))
				.andExpect(jsonPath("$.priority").value("CRITICAL"))
				.andExpect(jsonPath("$.assignee.id").value(assignee.id().toString()));

			send(owner, put("/api/v1/tasks/{id}", a), """
					{"title": "A", "priority": "LOW", "version": %d}""".formatted(version(a)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assignee").doesNotExist())
				.andExpect(jsonPath("$.dueDate").doesNotExist());
		}

		@Test
		void rejectsAStaleUpdate() throws Exception {
			String a = task(owner, "A");
			long stale = version(a);
			move(a, "DONE", null, null).andExpect(status().isOk());

			send(owner, put("/api/v1/tasks/{id}", a), """
					{"title": "A", "priority": "LOW", "version": %d}""".formatted(stale))
				.andExpect(status().isConflict());
		}

		@Test
		void membersDeleteOnlyTheirOwnTasksAndAdminsAnyTask() throws Exception {
			TestUser member = member("MEMBER");
			TestUser admin = member("ADMIN");
			String mine = task(member, "Mía");
			String others = task(owner, "Ajena");

			send(member, get("/api/v1/tasks/{id}", others)).andExpect(jsonPath("$.canDelete").value(false));
			send(member, delete("/api/v1/tasks/{id}", others)).andExpect(status().isForbidden());
			send(member, delete("/api/v1/tasks/{id}", mine)).andExpect(status().isNoContent());
			send(admin, delete("/api/v1/tasks/{id}", others)).andExpect(status().isNoContent());

			send(owner, get("/api/v1/tasks/{id}", others)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("task.not-found"));
		}

		@Test
		void strangersCannotSeeTasks() throws Exception {
			String a = task(owner, "A");
			TestUser stranger = TestUsers.register(mvc, "Ajeno");

			send(stranger, get("/api/v1/tasks/{id}", a)).andExpect(status().isNotFound());
			send(stranger, delete("/api/v1/tasks/{id}", a)).andExpect(status().isNotFound());
		}

	}

	@Nested
	class ListAndFilters {

		private TestUser member;

		@BeforeEach
		void createTasks() throws Exception {
			member = member("MEMBER");
			createTask(owner, """
					{"title": "Login", "priority": "LOW", "assigneeId": "%s"}""".formatted(member.id()));
			createTask(owner, """
					{"title": "Registro 100% listo", "priority": "CRITICAL"}""");
			createTask(owner, """
					{"title": "Logout", "priority": "HIGH", "dueDate": "2026-12-01"}""");
		}

		private ResultActions list(TestUser user, String query) throws Exception {
			return send(user, get("/api/v1/projects/{id}/tasks?" + query, projectId));
		}

		@Test
		void paginates() throws Exception {
			list(owner, "size=2&sort=number,asc").andExpect(status().isOk())
				.andExpect(jsonPath("$.items.length()").value(2))
				.andExpect(jsonPath("$.items[0].key").value(projectKey + "-1"))
				.andExpect(jsonPath("$.totalItems").value(3))
				.andExpect(jsonPath("$.totalPages").value(2));
			list(owner, "size=2&page=1&sort=number,asc").andExpect(jsonPath("$.items[0].key").value(projectKey + "-3"));
		}

		@Test
		void filtersByStatusPriorityAndAssignee() throws Exception {
			list(owner, "priority=HIGH&priority=CRITICAL").andExpect(jsonPath("$.totalItems").value(2));
			list(member, "assignee=me").andExpect(jsonPath("$.items[*].title").value(org.hamcrest.Matchers.contains("Login")));
			list(owner, "assignee=none").andExpect(jsonPath("$.totalItems").value(2));
			list(owner, "status=DONE").andExpect(jsonPath("$.totalItems").value(0));
		}

		@Test
		void searchesByTitleOrTaskNumber() throws Exception {
			list(owner, "q=LOG").andExpect(jsonPath("$.totalItems").value(2));
			list(owner, "q=" + projectKey + "-2").andExpect(jsonPath("$.items[0].title").value("Registro 100% listo"));
			send(owner, get("/api/v1/projects/{id}/tasks", projectId).param("q", "100%"))
				.andExpect(jsonPath("$.totalItems").value(1));
			list(owner, "q=_").andExpect(jsonPath("$.totalItems").value(0));
		}

		@Test
		void sortsByPriorityImportanceAndDueDateWithEmptyDatesLast() throws Exception {
			list(owner, "sort=priority,desc").andExpect(jsonPath("$.items[*].priority")
				.value(org.hamcrest.Matchers.contains("CRITICAL", "HIGH", "LOW")));
			list(owner, "sort=dueDate,asc").andExpect(jsonPath("$.items[0].title").value("Logout"));
		}

		@Test
		void rejectsInvalidParameters() throws Exception {
			list(owner, "sort=password,asc").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
			list(owner, "size=1000").andExpect(status().isBadRequest());
			list(owner, "status=PERDIDA").andExpect(status().isBadRequest());
		}

	}

}

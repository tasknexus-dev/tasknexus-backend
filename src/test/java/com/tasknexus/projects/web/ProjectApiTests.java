package com.tasknexus.projects.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import com.tasknexus.projects.events.MemberAdded;
import com.tasknexus.projects.events.MemberRemoved;
import com.tasknexus.projects.events.OwnershipTransferred;
import com.tasknexus.projects.events.ProjectArchived;
import com.tasknexus.projects.events.ProjectCreated;

/**
 * Proyectos, miembros y permisos contra PostgreSQL real. Cada prueba crea sus propios usuarios y
 * proyectos (con correo y clave únicos), así que no hace falta limpiar la base de datos.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class ProjectApiTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ApplicationEvents events;

	private TestUser owner;

	@BeforeEach
	void createOwner() throws Exception {
		owner = TestUsers.register(mvc, "Olga Propietaria");
	}

	private static String uniqueKey() {
		return "P" + UUID.randomUUID().toString().replace("-", "").substring(0, 7).toUpperCase(Locale.ROOT);
	}

	private ResultActions send(TestUser user, MockHttpServletRequestBuilder request) throws Exception {
		return mvc.perform(user.auth(request));
	}

	private ResultActions send(TestUser user, MockHttpServletRequestBuilder request, String json) throws Exception {
		return send(user, request.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions createProject(TestUser user, String key, String name) throws Exception {
		return send(user, post("/api/v1/projects"), """
				{"key": "%s", "name": "%s", "description": "Proyecto de prueba"}""".formatted(key, name));
	}

	/** Crea un proyecto de {@code owner} y devuelve su ID. */
	private String newProject() throws Exception {
		String body = createProject(owner, uniqueKey(), "Proyecto").andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	private ResultActions addMember(TestUser actor, String projectId, TestUser user, String role) throws Exception {
		return send(actor, post("/api/v1/projects/{id}/members", projectId), """
				{"userId": "%s", "role": "%s"}""".formatted(user.id(), role));
	}

	private TestUser memberWithRole(String projectId, String role) throws Exception {
		TestUser user = TestUsers.register(mvc, "Miembro " + role);
		addMember(owner, projectId, user, role).andExpect(status().isCreated());
		return user;
	}

	private ResultActions changeRole(TestUser actor, String projectId, TestUser member, String role)
			throws Exception {
		return send(actor, patch("/api/v1/projects/{id}/members/{userId}", projectId, member.id()), """
				{"role": "%s"}""".formatted(role));
	}

	private long versionOf(String projectId) throws Exception {
		String body = send(owner, get("/api/v1/projects/{id}", projectId)).andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(body, "$.version")).longValue();
	}

	@Nested
	class Projects {

		@Test
		void createsAProjectWithTheCreatorAsOwner() throws Exception {
			String key = uniqueKey();

			String body = createProject(owner, key.toLowerCase(Locale.ROOT), "  Portal web ")
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/v1/projects/")))
				.andExpect(jsonPath("$.key").value(key))
				.andExpect(jsonPath("$.name").value("Portal web"))
				.andExpect(jsonPath("$.owner.id").value(owner.id().toString()))
				.andExpect(jsonPath("$.owner.name").value("Olga Propietaria"))
				.andExpect(jsonPath("$.myRole").value("OWNER"))
				.andExpect(jsonPath("$.memberCount").value(1))
				.andExpect(jsonPath("$.archived").value(false))
				.andReturn()
				.getResponse()
				.getContentAsString();

			String id = JsonPath.read(body, "$.id");
			assertThat(events.stream(ProjectCreated.class)).anyMatch(e -> e.projectId().toString().equals(id));
		}

		@Test
		void rejectsATakenKey() throws Exception {
			String key = uniqueKey();
			createProject(owner, key, "Uno").andExpect(status().isCreated());

			createProject(TestUsers.register(mvc, "Otro"), key, "Dos").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("project.key.taken"));
		}

		@Test
		void validatesTheRequest() throws Exception {
			createProject(owner, "1X", "").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("validation.failed"))
				.andExpect(jsonPath("$.errors.length()").value(2));
		}

		@Test
		void listsOnlyMyProjectsSeparatingArchivedOnes() throws Exception {
			String active = newProject();
			String archived = newProject();
			send(owner, patch("/api/v1/projects/{id}/archive", archived)).andExpect(status().isOk());
			TestUser stranger = TestUsers.register(mvc, "Ajeno");
			createProject(stranger, uniqueKey(), "Ajeno").andExpect(status().isCreated());

			send(owner, get("/api/v1/projects")).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value(active))
				.andExpect(jsonPath("$[0].myRole").value("OWNER"))
				.andExpect(jsonPath("$[0].memberCount").value(1));
			send(owner, get("/api/v1/projects").param("archived", "true")).andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value(archived))
				.andExpect(jsonPath("$[0].archived").value(true));
		}

		@Test
		void hidesProjectsFromNonMembers() throws Exception {
			String id = newProject();
			TestUser stranger = TestUsers.register(mvc, "Ajeno");

			send(stranger, get("/api/v1/projects/{id}", id)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("project.not-found"));
			send(stranger, get("/api/v1/projects/{id}/members", id)).andExpect(status().isNotFound());
			send(stranger, delete("/api/v1/projects/{id}", id)).andExpect(status().isNotFound());
			send(stranger, get("/api/v1/projects/{id}", UUID.randomUUID())).andExpect(status().isNotFound());
		}

		@Test
		void requiresAuthentication() throws Exception {
			mvc.perform(get("/api/v1/projects")).andExpect(status().isUnauthorized());
		}

		@Test
		void rejectsAMalformedId() throws Exception {
			send(owner, get("/api/v1/projects/no-es-un-uuid")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
		}

		@Test
		void ownerUpdatesDetailsWithTheCurrentVersion() throws Exception {
			String id = newProject();
			long version = versionOf(id);

			send(owner, put("/api/v1/projects/{id}", id), """
					{"name": "Nuevo nombre", "description": null, "version": %d}""".formatted(version))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nuevo nombre"))
				.andExpect(jsonPath("$.description").doesNotExist());

			// La versión es opaca para el cliente: solo importa que cambie para detectar conflictos.
			assertThat(versionOf(id)).isGreaterThan(version);
		}

		@Test
		void rejectsAnUpdateBasedOnAStaleVersion() throws Exception {
			String id = newProject();
			long stale = versionOf(id);
			memberWithRole(id, "MEMBER");

			send(owner, put("/api/v1/projects/{id}", id), """
					{"name": "Nombre", "version": %d}""".formatted(stale))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("concurrency.conflict"));
		}

		@Test
		void onlyTheOwnerManagesTheProject() throws Exception {
			String id = newProject();
			TestUser admin = memberWithRole(id, "ADMIN");

			send(admin, put("/api/v1/projects/{id}", id), """
					{"name": "Nombre", "version": %d}""".formatted(versionOf(id)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("project.forbidden"));
			send(admin, patch("/api/v1/projects/{id}/archive", id)).andExpect(status().isForbidden());
			send(admin, delete("/api/v1/projects/{id}", id)).andExpect(status().isForbidden());
		}

		@Test
		void anArchivedProjectIsReadOnlyUntilRestored() throws Exception {
			String id = newProject();
			TestUser user = TestUsers.register(mvc, "Nuevo");

			send(owner, patch("/api/v1/projects/{id}/archive", id)).andExpect(status().isOk())
				.andExpect(jsonPath("$.archived").value(true));
			assertThat(events.stream(ProjectArchived.class)).anyMatch(e -> e.projectId().toString().equals(id));
			addMember(owner, id, user, "MEMBER").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("project.archived"));

			send(owner, patch("/api/v1/projects/{id}/restore", id)).andExpect(status().isOk())
				.andExpect(jsonPath("$.archived").value(false));
			addMember(owner, id, user, "MEMBER").andExpect(status().isCreated());
		}

		@Test
		void ownerDeletesTheProject() throws Exception {
			String id = newProject();
			memberWithRole(id, "MEMBER");

			send(owner, delete("/api/v1/projects/{id}", id)).andExpect(status().isNoContent());

			send(owner, get("/api/v1/projects/{id}", id)).andExpect(status().isNotFound());
		}

	}

	@Nested
	class Members {

		@Test
		void listsMembersOwnerFirstWithTheirUserData() throws Exception {
			String id = newProject();
			TestUser viewer = memberWithRole(id, "VIEWER");
			memberWithRole(id, "ADMIN");

			send(viewer, get("/api/v1/projects/{id}/members", id)).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].role").value("OWNER"))
				.andExpect(jsonPath("$[0].user.name").value("Olga Propietaria"))
				.andExpect(jsonPath("$[0].user.email").value(owner.email()))
				.andExpect(jsonPath("$[1].role").value("ADMIN"))
				.andExpect(jsonPath("$[2].role").value("VIEWER"));
		}

		@Test
		void ownerAddsAMember() throws Exception {
			String id = newProject();
			TestUser user = TestUsers.register(mvc, "Luis");

			addMember(owner, id, user, "MEMBER").andExpect(status().isCreated())
				.andExpect(jsonPath("$.user.id").value(user.id().toString()))
				.andExpect(jsonPath("$.user.name").value("Luis"))
				.andExpect(jsonPath("$.role").value("MEMBER"));

			assertThat(events.stream(MemberAdded.class)).anyMatch(e -> e.memberId().value().equals(user.id()));
			send(user, get("/api/v1/projects/{id}", id)).andExpect(status().isOk())
				.andExpect(jsonPath("$.myRole").value("MEMBER"))
				.andExpect(jsonPath("$.memberCount").value(2));
		}

		@Test
		void rejectsDuplicatesUnknownUsersAndTheOwnerRole() throws Exception {
			String id = newProject();
			TestUser member = memberWithRole(id, "MEMBER");

			addMember(owner, id, member, "VIEWER").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("project.member.duplicate"));
			addMember(owner, id, new TestUser(UUID.randomUUID(), "Nadie", "x", "x"), "MEMBER")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("user.not-found"));
			addMember(owner, id, TestUsers.register(mvc, "Otro"), "OWNER").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("project.owner.role-reserved"));
		}

		@Test
		void adminManagesMembersAndViewersButNotOtherAdmins() throws Exception {
			String id = newProject();
			TestUser admin = memberWithRole(id, "ADMIN");
			TestUser otherAdmin = memberWithRole(id, "ADMIN");
			TestUser newcomer = TestUsers.register(mvc, "Nuevo");

			addMember(admin, id, newcomer, "ADMIN").andExpect(status().isForbidden());
			addMember(admin, id, newcomer, "VIEWER").andExpect(status().isCreated());
			changeRole(admin, id, newcomer, "MEMBER").andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("MEMBER"));
			changeRole(admin, id, newcomer, "ADMIN").andExpect(status().isForbidden());
			changeRole(admin, id, otherAdmin, "MEMBER").andExpect(status().isForbidden());
			send(admin, delete("/api/v1/projects/{id}/members/{userId}", id, otherAdmin.id()))
				.andExpect(status().isForbidden());
			send(admin, delete("/api/v1/projects/{id}/members/{userId}", id, newcomer.id()))
				.andExpect(status().isNoContent());
		}

		@Test
		void membersAndViewersCannotManageMembers() throws Exception {
			String id = newProject();
			TestUser member = memberWithRole(id, "MEMBER");
			TestUser viewer = memberWithRole(id, "VIEWER");

			addMember(member, id, TestUsers.register(mvc, "Nuevo"), "VIEWER").andExpect(status().isForbidden());
			changeRole(viewer, id, member, "VIEWER").andExpect(status().isForbidden());
			send(member, delete("/api/v1/projects/{id}/members/{userId}", id, viewer.id()))
				.andExpect(status().isForbidden());
		}

		@Test
		void theOwnerCannotBeDemotedOrRemoved() throws Exception {
			String id = newProject();
			TestUser admin = memberWithRole(id, "ADMIN");
			TestUser ownerAsMember = new TestUser(owner.id(), owner.name(), owner.email(), owner.accessToken());

			changeRole(admin, id, ownerAsMember, "MEMBER").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("project.owner.role-locked"));
			send(owner, delete("/api/v1/projects/{id}/members/{userId}", id, owner.id()))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("project.owner.cannot-be-removed"));
		}

		@Test
		void anyMemberCanLeave() throws Exception {
			String id = newProject();
			TestUser viewer = memberWithRole(id, "VIEWER");

			send(viewer, delete("/api/v1/projects/{id}/members/{userId}", id, viewer.id()))
				.andExpect(status().isNoContent());

			assertThat(events.stream(MemberRemoved.class)).anyMatch(e -> e.memberId().value().equals(viewer.id()));
			send(viewer, get("/api/v1/projects/{id}", id)).andExpect(status().isNotFound());
		}

		@Test
		void changingTheRoleOfANonMemberIsNotFound() throws Exception {
			String id = newProject();

			changeRole(owner, id, TestUsers.register(mvc, "Ajeno"), "VIEWER").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("project.member.not-found"));
		}

		@Test
		void ownerTransfersOwnershipAndBecomesAdmin() throws Exception {
			String id = newProject();
			TestUser member = memberWithRole(id, "MEMBER");

			send(member, post("/api/v1/projects/{id}/ownership", id), """
					{"userId": "%s"}""".formatted(member.id())).andExpect(status().isForbidden());
			send(owner, post("/api/v1/projects/{id}/ownership", id), """
					{"userId": "%s"}""".formatted(member.id()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.owner.id").value(member.id().toString()))
				.andExpect(jsonPath("$.myRole").value("ADMIN"));

			assertThat(events.stream(OwnershipTransferred.class))
				.anyMatch(e -> e.newOwnerId().value().equals(member.id()));
			send(member, get("/api/v1/projects/{id}", id)).andExpect(jsonPath("$.myRole").value("OWNER"));
		}

	}

	@Nested
	class UserSearch {

		@Test
		void findsActiveUsersByNameOrEmailPrefix() throws Exception {
			String marker = "Zq" + UUID.randomUUID().toString().substring(0, 6);
			TestUser user = TestUsers.register(mvc, "Marta " + marker);

			send(owner, get("/api/v1/users").param("search", marker.toLowerCase(Locale.ROOT)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value(user.id().toString()))
				.andExpect(jsonPath("$[0].email").value(user.email()))
				.andExpect(jsonPath("$[0].passwordHash").doesNotExist());
			send(owner, get("/api/v1/users").param("search", user.email().substring(0, 20).toUpperCase(Locale.ROOT)))
				.andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.hasItem(user.id().toString())));
		}

		@Test
		void ignoresTooShortTermsAndTreatsWildcardsLiterally() throws Exception {
			send(owner, get("/api/v1/users").param("search", "a")).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
			send(owner, get("/api/v1/users").param("search", "%%")).andExpect(jsonPath("$.length()").value(0));
		}

		@Test
		void limitsTheNumberOfResults() throws Exception {
			String marker = "Lm" + UUID.randomUUID().toString().substring(0, 6);
			for (int i = 0; i < 12; i++) {
				TestUsers.register(mvc, marker + " " + i);
			}

			String body = send(owner, get("/api/v1/users").param("search", marker)).andReturn()
				.getResponse()
				.getContentAsString();
			List<String> ids = JsonPath.read(body, "$[*].id");
			assertThat(ids).hasSize(10);
		}

		@Test
		void requiresAuthentication() throws Exception {
			mvc.perform(get("/api/v1/users").param("search", "ana")).andExpect(status().isUnauthorized());
		}

	}

}

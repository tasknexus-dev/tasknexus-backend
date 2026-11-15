package com.tasknexus.projects;

import static com.tasknexus.projects.ProjectRole.ADMIN;
import static com.tasknexus.projects.ProjectRole.MEMBER;
import static com.tasknexus.projects.ProjectRole.OWNER;
import static com.tasknexus.projects.ProjectRole.VIEWER;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Matriz de permisos de docs/PLAN.md §5. */
class ProjectRoleTests {

	@ParameterizedTest(name = "{0}: tareas={1}, miembros={2}, proyecto={3}")
	@CsvSource({ "OWNER, true, true, true", "ADMIN, true, true, false", "MEMBER, true, false, false",
			"VIEWER, false, false, false" })
	void permissionMatrix(ProjectRole role, boolean editTasks, boolean manageMembers, boolean manageProject) {
		assertThat(role.canViewProject()).isTrue();
		assertThat(role.canEditTasks()).isEqualTo(editTasks);
		assertThat(role.canManageMembers()).isEqualTo(manageMembers);
		assertThat(role.canManageProject()).isEqualTo(manageProject);
	}

	@ParameterizedTest(name = "{0} puede asignar {1}: {2}")
	@CsvSource({ "OWNER, OWNER, false", "OWNER, ADMIN, true", "OWNER, MEMBER, true", "OWNER, VIEWER, true",
			"ADMIN, OWNER, false", "ADMIN, ADMIN, false", "ADMIN, MEMBER, true", "ADMIN, VIEWER, true",
			"MEMBER, MEMBER, false", "MEMBER, VIEWER, false", "VIEWER, VIEWER, false" })
	void whoCanAssignWhichRole(ProjectRole actor, ProjectRole target, boolean allowed) {
		assertThat(actor.canAssign(target)).isEqualTo(allowed);
	}

	@ParameterizedTest
	@CsvSource({ "MEMBER", "VIEWER" })
	void rolesWithoutMemberManagementCannotAssignAnything(ProjectRole actor) {
		for (ProjectRole target : new ProjectRole[] { OWNER, ADMIN, MEMBER, VIEWER }) {
			assertThat(actor.canAssign(target)).isFalse();
		}
	}

}

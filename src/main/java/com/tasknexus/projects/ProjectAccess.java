package com.tasknexus.projects;

import java.util.Objects;

import com.tasknexus.identity.UserId;

/**
 * Lo que un usuario puede hacer en un proyecto, para otros contextos (p. ej. work). Se obtiene con
 * {@link ProjectAccessApi}; si el usuario no es miembro, no hay {@code ProjectAccess}.
 */
public record ProjectAccess(ProjectId projectId, String projectKey, UserId userId, ProjectRole role,
		boolean archived) {

	public ProjectAccess {
		Objects.requireNonNull(projectId, "projectId");
		Objects.requireNonNull(projectKey, "projectKey");
		Objects.requireNonNull(userId, "userId");
		Objects.requireNonNull(role, "role");
	}

	/** Crear, editar y mover tareas; comentar. Un proyecto archivado no admite cambios. */
	public boolean canEditTasks() {
		return !archived && role.canEditTasks();
	}

	/** Borrar tareas de otros (las propias las puede borrar quien pueda editarlas). */
	public boolean canManageTasks() {
		return !archived && role.canManageMembers();
	}

}

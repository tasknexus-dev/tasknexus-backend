package com.tasknexus.work;

import java.util.Objects;

import com.tasknexus.projects.ProjectId;

/** Datos mínimos de una tarea para otros contextos (p. ej. el registro de actividad). */
public record TaskRef(TaskId id, ProjectId projectId, int number, String title) {

	public TaskRef {
		Objects.requireNonNull(id, "id");
		Objects.requireNonNull(projectId, "projectId");
		Objects.requireNonNull(title, "title");
	}

}

package com.tasknexus.work.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.tasknexus.identity.UserSummary;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskPriority;
import com.tasknexus.work.TaskStatus;

/** Modelos de lectura de work (CQRS ligero: datos para mostrar, no agregados). */
public final class TaskViews {

	private TaskViews() {
	}

	/** Tarjeta del tablero o fila del listado. {@code position} solo sirve para ordenar. */
	public record TaskSummary(TaskId id, ProjectId projectId, String key, int number, String title,
			TaskStatus status, TaskPriority priority, String position, UserSummary assignee, LocalDate dueDate,
			Instant createdAt, Instant updatedAt, long version) {
	}

	public record BoardColumn(TaskStatus status, List<TaskSummary> tasks) {
	}

	public record Board(ProjectId projectId, String projectKey, List<BoardColumn> columns) {
	}

	/** Ficha completa de una tarea, con lo que el usuario actual puede hacer con ella. */
	public record TaskDetails(TaskSummary summary, String description, UserSummary reporter, Instant completedAt,
			boolean canEdit, boolean canDelete) {
	}

}

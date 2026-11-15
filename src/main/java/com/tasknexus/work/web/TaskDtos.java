package com.tasknexus.work.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.tasknexus.identity.UserId;
import com.tasknexus.identity.UserSummary;
import com.tasknexus.shared.application.PageResult;
import com.tasknexus.work.TaskPriority;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.application.TaskData;
import com.tasknexus.work.application.TaskViews.Board;
import com.tasknexus.work.application.TaskViews.BoardColumn;
import com.tasknexus.work.application.TaskViews.TaskDetails;
import com.tasknexus.work.application.TaskViews.TaskSummary;

/** Cuerpos de petición y respuesta de la API de tareas y tablero. */
final class TaskDtos {

	private TaskDtos() {
	}

	record CreateTaskRequest(
			@NotBlank(message = "El título es obligatorio") @Size(max = 200,
					message = "El título admite como máximo 200 caracteres") String title,
			@Size(max = 10_000, message = "La descripción admite como máximo 10 000 caracteres") String description,
			TaskPriority priority, LocalDate dueDate, UUID assigneeId) {

		TaskData toData() {
			return new TaskData(title, description, priority == null ? TaskPriority.MEDIUM : priority, dueDate,
					assigneeId == null ? null : new UserId(assigneeId));
		}
	}

	/** Reemplaza todos los campos editables: {@code null} en fecha o responsable los quita. */
	record UpdateTaskRequest(
			@NotBlank(message = "El título es obligatorio") @Size(max = 200,
					message = "El título admite como máximo 200 caracteres") String title,
			@Size(max = 10_000, message = "La descripción admite como máximo 10 000 caracteres") String description,
			@NotNull(message = "Elige una prioridad") TaskPriority priority, LocalDate dueDate, UUID assigneeId,
			@NotNull(message = "Falta la versión de la tarea") Long version) {

		TaskData toData() {
			return new TaskData(title, description, priority, dueDate,
					assigneeId == null ? null : new UserId(assigneeId));
		}
	}

	/**
	 * Mover una tarjeta: columna destino y sus nuevas vecinas (la de encima y la de debajo), que
	 * pueden faltar si queda al principio o al final.
	 */
	record MoveTaskRequest(@NotNull(message = "Elige la columna") TaskStatus status, UUID previousTaskId,
			UUID nextTaskId, @NotNull(message = "Falta la versión de la tarea") Long version) {
	}

	record UserRef(UUID id, String name, String email, String avatarUrl) {

		static UserRef from(UserSummary user) {
			return user == null ? null : new UserRef(user.id().value(), user.name(), user.email(), user.avatarUrl());
		}
	}

	record TaskSummaryResponse(UUID id, UUID projectId, String key, int number, String title, TaskStatus status,
			TaskPriority priority, String position, UserRef assignee, LocalDate dueDate, Instant createdAt,
			Instant updatedAt, long version) {

		static TaskSummaryResponse from(TaskSummary task) {
			return new TaskSummaryResponse(task.id().value(), task.projectId().value(), task.key(), task.number(),
					task.title(), task.status(), task.priority(), task.position(), UserRef.from(task.assignee()),
					task.dueDate(), task.createdAt(), task.updatedAt(), task.version());
		}
	}

	record TaskResponse(UUID id, UUID projectId, String key, int number, String title, String description,
			TaskStatus status, TaskPriority priority, UserRef assignee, UserRef reporter, LocalDate dueDate,
			Instant completedAt, Instant createdAt, Instant updatedAt, long version, boolean canEdit,
			boolean canDelete) {

		static TaskResponse from(TaskDetails details) {
			TaskSummary task = details.summary();
			return new TaskResponse(task.id().value(), task.projectId().value(), task.key(), task.number(),
					task.title(), details.description(), task.status(), task.priority(), UserRef.from(task.assignee()),
					UserRef.from(details.reporter()), task.dueDate(), details.completedAt(), task.createdAt(),
					task.updatedAt(), task.version(), details.canEdit(), details.canDelete());
		}
	}

	record BoardColumnResponse(TaskStatus status, List<TaskSummaryResponse> tasks) {

		static BoardColumnResponse from(BoardColumn column) {
			return new BoardColumnResponse(column.status(),
					column.tasks().stream().map(TaskSummaryResponse::from).toList());
		}
	}

	record BoardResponse(UUID projectId, String projectKey, List<BoardColumnResponse> columns) {

		static BoardResponse from(Board board) {
			return new BoardResponse(board.projectId().value(), board.projectKey(),
					board.columns().stream().map(BoardColumnResponse::from).toList());
		}
	}

	record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

		static PageResponse<TaskSummaryResponse> from(PageResult<TaskSummary> page) {
			return new PageResponse<>(page.items().stream().map(TaskSummaryResponse::from).toList(), page.page(),
					page.size(), page.totalItems(), page.totalPages());
		}
	}

}

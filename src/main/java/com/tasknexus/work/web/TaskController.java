package com.tasknexus.work.web;

import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tasknexus.identity.CurrentUser;
import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskPriority;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.application.TaskQueries;
import com.tasknexus.work.application.TaskSearch;
import com.tasknexus.work.application.TaskService;
import com.tasknexus.work.domain.task.Task;
import com.tasknexus.work.web.TaskDtos.BoardResponse;
import com.tasknexus.work.web.TaskDtos.CreateTaskRequest;
import com.tasknexus.work.web.TaskDtos.MoveTaskRequest;
import com.tasknexus.work.web.TaskDtos.PageResponse;
import com.tasknexus.work.web.TaskDtos.TaskResponse;
import com.tasknexus.work.web.TaskDtos.TaskSummaryResponse;
import com.tasknexus.work.web.TaskDtos.UpdateTaskRequest;

/** Tareas de un proyecto: tablero Kanban, listado con filtros y operaciones sobre cada tarea. */
@RestController
@RequestMapping("/api/v1")
class TaskController {

	private static final String SORT_FORMAT = "^(createdAt|updatedAt|dueDate|priority|number|title)(,(asc|desc))?$";

	private final TaskService service;

	private final TaskQueries queries;

	TaskController(TaskService service, TaskQueries queries) {
		this.service = service;
		this.queries = queries;
	}

	@GetMapping("/projects/{projectId}/board")
	BoardResponse board(@CurrentUser UserId me, @PathVariable UUID projectId) {
		return BoardResponse.from(queries.board(me, new ProjectId(projectId)));
	}

	/**
	 * {@code assignee}: ID de usuario, {@code me} o {@code none}. {@code status} y {@code priority}
	 * admiten varios valores. {@code q} busca en el título o por número ({@code 42}, {@code TN-42}).
	 */
	@GetMapping("/projects/{projectId}/tasks")
	PageResponse<TaskSummaryResponse> list(@CurrentUser UserId me, @PathVariable UUID projectId,
			@RequestParam(name = "status", required = false) List<TaskStatus> statuses,
			@RequestParam(name = "priority", required = false) List<TaskPriority> priorities,
			@RequestParam(name = "assignee", required = false) @Pattern(
					regexp = "^(me|none|[0-9a-fA-F-]{36})$") String assignee,
			@RequestParam(name = "q", required = false) String text,
			@RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
			@RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(TaskQueries.MAX_PAGE_SIZE) int size,
			@RequestParam(name = "sort", defaultValue = "updatedAt,desc") @Pattern(regexp = SORT_FORMAT) String sort) {
		UserId assigneeId = switch (assignee == null ? "" : assignee) {
			case "", "none" -> null;
			case "me" -> me;
			default -> new UserId(UUID.fromString(assignee));
		};
		var filter = new TaskSearch.Filter(new ProjectId(projectId), toSet(statuses), toSet(priorities), assigneeId,
				"none".equals(assignee), text);
		return PageResponse.from(queries.list(me, filter, TaskSearch.Sort.parse(sort), page, size));
	}

	@PostMapping("/projects/{projectId}/tasks")
	ResponseEntity<TaskResponse> create(@CurrentUser UserId me, @PathVariable UUID projectId,
			@Valid @RequestBody CreateTaskRequest request) {
		TaskId id = service.create(me, new ProjectId(projectId), request.toData());
		return ResponseEntity.created(URI.create("/api/v1/tasks/" + id)).body(details(me, id));
	}

	@GetMapping("/tasks/{taskId}")
	TaskResponse get(@CurrentUser UserId me, @PathVariable UUID taskId) {
		return details(me, new TaskId(taskId));
	}

	@PutMapping("/tasks/{taskId}")
	TaskResponse update(@CurrentUser UserId me, @PathVariable UUID taskId,
			@Valid @RequestBody UpdateTaskRequest request) {
		TaskId id = new TaskId(taskId);
		service.update(me, id, request.toData(), request.version());
		return details(me, id);
	}

	/** Devuelve la tarjeta con su nueva posición y versión. */
	@PatchMapping("/tasks/{taskId}/move")
	TaskSummaryResponse move(@CurrentUser UserId me, @PathVariable UUID taskId,
			@Valid @RequestBody MoveTaskRequest request) {
		Task moved = service.move(me, new TaskId(taskId), request.status(), taskId(request.previousTaskId()),
				taskId(request.nextTaskId()), request.version());
		return TaskSummaryResponse.from(queries.summaryOf(me, moved));
	}

	@DeleteMapping("/tasks/{taskId}")
	ResponseEntity<Void> delete(@CurrentUser UserId me, @PathVariable UUID taskId) {
		service.delete(me, new TaskId(taskId));
		return ResponseEntity.noContent().build();
	}

	private TaskResponse details(UserId me, TaskId id) {
		return TaskResponse.from(queries.details(me, id));
	}

	private static <T> Set<T> toSet(List<T> values) {
		return values == null ? Set.of() : Set.copyOf(values);
	}

	private static TaskId taskId(UUID value) {
		return value == null ? null : new TaskId(value);
	}

}

package com.tasknexus.analytics.web;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tasknexus.analytics.application.ActivityQueries;
import com.tasknexus.analytics.application.ActivityQueries.ActivityView;
import com.tasknexus.analytics.domain.ActivityAction;
import com.tasknexus.identity.CurrentUser;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.UserSummary;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.application.PageResult;
import com.tasknexus.work.TaskId;

/** Historial de actividad de un proyecto (opcionalmente, de una de sus tareas). */
@RestController
@RequestMapping("/api/v1")
class ActivityController {

	private final ActivityQueries queries;

	ActivityController(ActivityQueries queries) {
		this.queries = queries;
	}

	@GetMapping("/projects/{projectId}/activity")
	ActivityPage activity(@CurrentUser UserId me, @PathVariable UUID projectId,
			@RequestParam(name = "taskId", required = false) UUID taskId,
			@RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
			@RequestParam(name = "size", defaultValue = "30") @Min(1) @Max(ActivityQueries.MAX_PAGE_SIZE) int size) {
		PageResult<ActivityView> result = queries.ofProject(me, new ProjectId(projectId),
				Optional.ofNullable(taskId).map(TaskId::new), page, size);
		return new ActivityPage(result.items().stream().map(ActivityResponse::from).toList(), result.page(),
				result.size(), result.totalItems(), result.totalPages());
	}

	record UserRef(UUID id, String name, String avatarUrl) {

		static UserRef from(UserSummary user) {
			return user == null ? null : new UserRef(user.id().value(), user.name(), user.avatarUrl());
		}
	}

	record TaskRef(UUID id, String key, String title) {
	}

	/**
	 * {@code from}/{@code to}: estados de la tarea en {@code TASK_MOVED}, roles en
	 * {@code MEMBER_ROLE_CHANGED} y el rol asignado ({@code to}) en {@code MEMBER_ADDED}.
	 * {@code subject}: miembro afectado o nuevo responsable ({@code null} al quitar el responsable).
	 */
	record ActivityResponse(UUID id, ActivityAction action, Instant occurredAt, UserRef actor, TaskRef task,
			UserRef subject, String from, String to) {

		static ActivityResponse from(ActivityView view) {
			TaskRef task = view.task() == null ? null
					: new TaskRef(view.task().id().value(), view.task().key(), view.task().title());
			return new ActivityResponse(view.id(), view.action(), view.occurredAt(), UserRef.from(view.actor()), task,
					UserRef.from(view.subject()), view.from(), view.to());
		}
	}

	record ActivityPage(List<ActivityResponse> items, int page, int size, long totalItems, int totalPages) {
	}

}

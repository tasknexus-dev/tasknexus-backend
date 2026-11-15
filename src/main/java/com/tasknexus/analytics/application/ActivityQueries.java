package com.tasknexus.analytics.application;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.analytics.domain.ActivityAction;
import com.tasknexus.analytics.domain.ActivityEntry;
import com.tasknexus.identity.UserDirectory;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.UserSummary;
import com.tasknexus.projects.ProjectAccess;
import com.tasknexus.projects.ProjectAccessApi;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.application.PageResult;
import com.tasknexus.shared.domain.NotFoundException;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskKey;

/** Historial de un proyecto. Lo ve cualquier miembro (también los observadores); los demás, 404. */
@Service
@Transactional(readOnly = true)
public class ActivityQueries {

	public static final int MAX_PAGE_SIZE = 100;

	/** Tarea de una entrada. {@code key} y {@code title} son los que tenía al registrarse. */
	public record TaskInfo(TaskId id, String key, String title) {
	}

	public record ActivityView(UUID id, ActivityAction action, Instant occurredAt, UserSummary actor, TaskInfo task,
			UserSummary subject, String from, String to) {
	}

	private final ActivityLog log;

	private final ProjectAccessApi projects;

	private final UserDirectory users;

	ActivityQueries(ActivityLog log, ProjectAccessApi projects, UserDirectory users) {
		this.log = log;
		this.projects = projects;
		this.users = users;
	}

	public PageResult<ActivityView> ofProject(UserId viewer, ProjectId projectId, Optional<TaskId> task, int page,
			int size) {
		ProjectAccess access = projects.accessOf(projectId, viewer)
			.orElseThrow(() -> new NotFoundException("project.not-found", "El proyecto no existe"));
		PageResult<ActivityEntry> entries = log.page(projectId, task, Math.max(page, 0),
				Math.clamp(size, 1, MAX_PAGE_SIZE));
		Map<UserId, UserSummary> people = users.findAll(entries.items()
			.stream()
			.flatMap(entry -> Stream.of(entry.actor(), entry.subject()))
			.filter(Objects::nonNull)
			.distinct()
			.toList());
		return entries.map(entry -> view(entry, access.projectKey(), people));
	}

	private static ActivityView view(ActivityEntry entry, String projectKey, Map<UserId, UserSummary> people) {
		TaskInfo task = entry.task() == null ? null
				: new TaskInfo(entry.task().id(),
						entry.task().number() == null ? null : new TaskKey(projectKey, entry.task().number()).toString(),
						entry.task().title());
		return new ActivityView(entry.id(), entry.action(), entry.occurredAt(), person(people, entry.actor()), task,
				entry.subject() == null ? null : person(people, entry.subject()), entry.from(), entry.to());
	}

	private static UserSummary person(Map<UserId, UserSummary> people, UserId id) {
		return people.getOrDefault(id, new UserSummary(id, "Usuario desconocido", null, null));
	}

}

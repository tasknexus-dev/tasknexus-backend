package com.tasknexus.work.application;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.UserDirectory;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.UserSummary;
import com.tasknexus.projects.ProjectAccess;
import com.tasknexus.projects.ProjectAccessApi;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.application.PageResult;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.application.TaskViews.Board;
import com.tasknexus.work.application.TaskViews.BoardColumn;
import com.tasknexus.work.application.TaskViews.TaskDetails;
import com.tasknexus.work.application.TaskViews.TaskSummary;
import com.tasknexus.work.domain.task.Task;
import com.tasknexus.work.domain.task.TaskRepository;

/** Consultas de tareas. Todas exigen que quien pregunta sea miembro del proyecto (si no, 404). */
@Service
@Transactional(readOnly = true)
public class TaskQueries {

	public static final int MAX_PAGE_SIZE = 100;

	private final TaskRepository tasks;

	private final TaskSearch search;

	private final ProjectAccessApi projects;

	private final UserDirectory users;

	TaskQueries(TaskRepository tasks, TaskSearch search, ProjectAccessApi projects, UserDirectory users) {
		this.tasks = tasks;
		this.search = search;
		this.projects = projects;
		this.users = users;
	}

	/** Las cuatro columnas siempre aparecen, aunque estén vacías, en el orden de {@link TaskStatus}. */
	public Board board(UserId viewer, ProjectId projectId) {
		ProjectAccess access = access(projectId, viewer);
		List<Task> all = search.board(projectId);
		Map<UserId, UserSummary> people = users.findAll(assignees(all));
		List<BoardColumn> columns = Arrays.stream(TaskStatus.values())
			.map(status -> new BoardColumn(status,
					all.stream()
						.filter(task -> task.status() == status)
						.sorted((a, b) -> a.position().compareTo(b.position()))
						.map(task -> summary(task, access.projectKey(), people))
						.toList()))
			.toList();
		return new Board(projectId, access.projectKey(), columns);
	}

	public PageResult<TaskSummary> list(UserId viewer, TaskSearch.Filter filter, TaskSearch.Sort sort, int page,
			int size) {
		ProjectAccess access = access(filter.projectId(), viewer);
		PageResult<Task> result = search.search(filter, sort, Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
		Map<UserId, UserSummary> people = users.findAll(assignees(result.items()));
		return result.map(task -> summary(task, access.projectKey(), people));
	}

	public TaskDetails details(UserId viewer, TaskId taskId) {
		Task task = tasks.findById(taskId).orElseThrow(TaskService::taskNotFound);
		ProjectAccess access = projects.accessOf(task.projectId(), viewer).orElseThrow(TaskService::taskNotFound);
		return details(task, access);
	}

	/** Tarjeta de una tarea recién modificada (p. ej. tras moverla). */
	public TaskSummary summaryOf(UserId viewer, Task task) {
		ProjectAccess access = projects.accessOf(task.projectId(), viewer).orElseThrow(TaskService::taskNotFound);
		return summary(task, access.projectKey(), users.findAll(assignees(List.of(task))));
	}

	private TaskDetails details(Task task, ProjectAccess access) {
		List<UserId> ids = new ArrayList<>(assignees(List.of(task)));
		ids.add(task.reporterId());
		Map<UserId, UserSummary> people = users.findAll(ids);
		return new TaskDetails(summary(task, access.projectKey(), people), task.description().orElse(null),
				person(people, task.reporterId()), task.completedAt().orElse(null), access.canEditTasks(),
				TaskService.canDelete(access, task));
	}

	private ProjectAccess access(ProjectId projectId, UserId viewer) {
		return projects.accessOf(projectId, viewer).orElseThrow(TaskService::projectNotFound);
	}

	private static TaskSummary summary(Task task, String projectKey, Map<UserId, UserSummary> people) {
		return new TaskSummary(task.id(), task.projectId(), task.keyIn(projectKey).toString(), task.number(),
				task.title(), task.status(), task.priority(), task.position().value().toPlainString(),
				task.assigneeId().map(id -> person(people, id)).orElse(null), task.dueDate().orElse(null),
				task.createdAt(), task.updatedAt(), task.version());
	}

	private static Collection<UserId> assignees(Collection<Task> tasks) {
		return tasks.stream().flatMap(task -> task.assigneeId().stream()).distinct().toList();
	}

	private static UserSummary person(Map<UserId, UserSummary> people, UserId id) {
		return people.getOrDefault(id, new UserSummary(id, "Usuario desconocido", null, null));
	}

}

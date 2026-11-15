package com.tasknexus.work.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectAccess;
import com.tasknexus.projects.ProjectAccessApi;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.application.DomainEventPublisher;
import com.tasknexus.shared.domain.ConflictException;
import com.tasknexus.shared.domain.DomainException;
import com.tasknexus.shared.domain.ForbiddenException;
import com.tasknexus.shared.domain.NotFoundException;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.domain.task.Position;
import com.tasknexus.work.domain.task.Task;
import com.tasknexus.work.domain.task.TaskNumberGenerator;
import com.tasknexus.work.domain.task.TaskRepository;

/**
 * Casos de uso que modifican tareas. Los permisos y las reglas que cruzan agregados (el responsable
 * debe ser miembro, el proyecto no puede estar archivado) se comprueban con {@link ProjectAccessApi}.
 * <p>
 * Quien no es miembro del proyecto recibe 404; un observador, 403; un proyecto archivado, 422.
 */
@Service
public class TaskService {

	private final TaskRepository tasks;

	private final TaskNumberGenerator numbers;

	private final ProjectAccessApi projects;

	private final DomainEventPublisher events;

	private final Clock clock;

	TaskService(TaskRepository tasks, TaskNumberGenerator numbers, ProjectAccessApi projects,
			DomainEventPublisher events, Clock clock) {
		this.tasks = tasks;
		this.numbers = numbers;
		this.projects = projects;
		this.events = events;
		this.clock = clock;
	}

	/** CreateTask: la tarea entra al final de la columna {@code TODO}. */
	@Transactional
	public TaskId create(UserId actor, ProjectId projectId, TaskData data) {
		requireEdit(projects.accessOf(projectId, actor).orElseThrow(TaskService::projectNotFound));
		UserId assignee = validAssignee(projectId, data.assignee());
		Instant now = clock.instant();
		Position position = tasks.findLastPosition(projectId, TaskStatus.TODO)
			.map(Position::after)
			.orElseGet(Position::first);
		Task task = Task.create(projectId, numbers.nextNumber(projectId), data.title(), data.description(),
				data.priority(), data.dueDate(), position, actor, now);
		task.assignTo(assignee, actor, now);
		return saveAndPublish(task).id();
	}

	/** UpdateTask: {@code expectedVersion} evita pisar cambios guardados por otra persona. */
	@Transactional
	public void update(UserId actor, TaskId taskId, TaskData data, long expectedVersion) {
		Task task = load(taskId, actor);
		requireEdit(accessTo(task, actor));
		task.ensureVersion(expectedVersion);
		UserId assignee = validAssignee(task.projectId(), data.assignee());
		Instant now = clock.instant();
		task.rename(data.title(), now);
		task.describe(data.description(), now);
		task.reprioritize(data.priority(), now);
		task.reschedule(data.dueDate(), now);
		task.assignTo(assignee, actor, now);
		saveAndPublish(task);
	}

	/**
	 * MoveTask: coloca la tarjeta en la columna {@code target}, entre {@code previousId} (la tarjeta
	 * de encima) y {@code nextId} (la de debajo); cualquiera puede ser {@code null} (principio o final).
	 * Si faltan las dos, va al final de la columna.
	 * Si las vecinas ya no están donde el cliente creía, responde 409 para que recargue el tablero.
	 */
	@Transactional
	public Task move(UserId actor, TaskId taskId, TaskStatus target, TaskId previousId, TaskId nextId,
			long expectedVersion) {
		Task task = load(taskId, actor);
		requireEdit(accessTo(task, actor));
		task.ensureVersion(expectedVersion);
		Optional<Position> position = positionBetween(task, target, previousId, nextId);
		if (position.isEmpty()) {
			// Tras muchas inserciones en el mismo hueco se acaban los decimales: se renumera la columna.
			tasks.rebalanceColumn(task.projectId(), target);
			task = load(taskId, actor);
			position = positionBetween(task, target, previousId, nextId);
		}
		task.moveTo(target, position.orElseThrow(), actor, clock.instant());
		return saveAndPublish(task);
	}

	/** DeleteTask: quien la creó (si puede editar tareas) o un OWNER/ADMIN. */
	@Transactional
	public void delete(UserId actor, TaskId taskId) {
		Task task = load(taskId, actor);
		ProjectAccess access = requireEdit(accessTo(task, actor));
		if (!canDelete(access, task)) {
			throw forbidden();
		}
		task.markDeleted(actor, clock.instant());
		tasks.delete(task);
		events.publishFrom(task);
	}

	static boolean canDelete(ProjectAccess access, Task task) {
		return access.canManageTasks() || (access.canEditTasks() && task.reporterId().equals(access.userId()));
	}

	private Optional<Position> positionBetween(Task task, TaskStatus target, TaskId previousId, TaskId nextId) {
		Position previous = neighbour(task, target, previousId);
		Position next = neighbour(task, target, nextId);
		if (previous == null && next == null) {
			// Sin vecinas (columna vacía o cambio de estado desde el detalle): al final de la columna.
			previous = tasks.findLastPosition(task.projectId(), target)
				.filter(last -> !(task.status() == target && last.equals(task.position())))
				.orElse(null);
		}
		if (previous != null && next != null && previous.compareTo(next) >= 0) {
			throw boardOutdated();
		}
		try {
			return Optional.of(Position.between(previous, next));
		}
		catch (DomainException ex) {
			if ("task.position.exhausted".equals(ex.code())) {
				return Optional.empty();
			}
			throw ex;
		}
	}

	private Position neighbour(Task task, TaskStatus target, TaskId neighbourId) {
		if (neighbourId == null) {
			return null;
		}
		if (neighbourId.equals(task.id())) {
			throw new DomainException("task.move.invalid", "Una tarjeta no puede ser vecina de sí misma");
		}
		Task neighbour = tasks.findById(neighbourId)
			.filter(candidate -> candidate.projectId().equals(task.projectId()))
			.filter(candidate -> candidate.status() == target)
			.orElseThrow(TaskService::boardOutdated);
		return neighbour.position();
	}

	private UserId validAssignee(ProjectId projectId, UserId assignee) {
		if (assignee != null && !projects.isMember(projectId, assignee)) {
			throw new DomainException("task.assignee.not-member", "El responsable debe ser miembro del proyecto");
		}
		return assignee;
	}

	private Task load(TaskId taskId, UserId actor) {
		return tasks.findById(taskId)
			.filter(task -> projects.isMember(task.projectId(), actor))
			.orElseThrow(TaskService::taskNotFound);
	}

	private ProjectAccess accessTo(Task task, UserId actor) {
		return projects.accessOf(task.projectId(), actor).orElseThrow(TaskService::taskNotFound);
	}

	private Task saveAndPublish(Task task) {
		Task saved = tasks.save(task);
		events.publishFrom(saved);
		return saved;
	}

	static ProjectAccess requireEdit(ProjectAccess access) {
		if (access.archived()) {
			throw new DomainException("project.archived", "El proyecto está archivado y no admite cambios");
		}
		if (!access.canEditTasks()) {
			throw forbidden();
		}
		return access;
	}

	static NotFoundException projectNotFound() {
		return new NotFoundException("project.not-found", "El proyecto no existe");
	}

	static NotFoundException taskNotFound() {
		return new NotFoundException("task.not-found", "La tarea no existe");
	}

	private static ConflictException boardOutdated() {
		return new ConflictException("task.board.outdated",
				"El tablero ha cambiado mientras movías la tarjeta. Recarga e inténtalo de nuevo.");
	}

	static ForbiddenException forbidden() {
		return new ForbiddenException("project.forbidden", "Tu rol en el proyecto no permite esta acción");
	}

}

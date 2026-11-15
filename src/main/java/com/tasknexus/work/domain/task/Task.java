package com.tasknexus.work.domain.task;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.AggregateRoot;
import com.tasknexus.shared.domain.ConcurrencyConflictException;
import com.tasknexus.shared.domain.DomainException;
import com.tasknexus.shared.domain.Validations;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskKey;
import com.tasknexus.work.TaskPriority;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.events.TaskAssigned;
import com.tasknexus.work.events.TaskCompleted;
import com.tasknexus.work.events.TaskCreated;
import com.tasknexus.work.events.TaskDeleted;
import com.tasknexus.work.events.TaskMoved;
import com.tasknexus.work.events.TaskReopened;

/**
 * Agregado Task. Invariantes:
 * <ul>
 * <li>Título obligatorio (máx. 200); descripción opcional (máx. 10 000).</li>
 * <li>{@code completedAt} tiene valor si y solo si el estado es {@code DONE}.</li>
 * <li>Solo cambia mediante métodos de negocio; no hay setters públicos.</li>
 * </ul>
 * Las reglas que dependen de otros agregados (el responsable debe ser miembro, el proyecto no puede
 * estar archivado) las comprueba el caso de uso.
 */
@Entity
@Table(name = "tasks")
public class Task extends AggregateRoot {

	public static final int TITLE_MAX = 200;

	public static final int DESCRIPTION_MAX = 10_000;

	@Id
	private UUID id;

	@Column(name = "project_id", nullable = false, updatable = false)
	private UUID projectId;

	@Column(nullable = false, updatable = false)
	private int number;

	@Column(nullable = false, length = TITLE_MAX)
	private String title;

	@Column(length = DESCRIPTION_MAX)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private TaskStatus status;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private TaskPriority priority;

	@Column(nullable = false, precision = 38, scale = Position.SCALE)
	private Position position;

	@Column(name = "assignee_id")
	private UUID assigneeId;

	@Column(name = "reporter_id", nullable = false, updatable = false)
	private UUID reporterId;

	@Column(name = "due_date")
	private LocalDate dueDate;

	@Column(name = "completed_at")
	private Instant completedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	// No se llama "version": Spring Data leería el método version() (0 si es nulo) y trataría
	// la entidad nueva como existente, haciendo merge en lugar de persist.
	@Version
	@Column(name = "version")
	private Long lockVersion;

	protected Task() {
		// requerido por JPA
	}

	/** Crea una tarea en la columna {@code TODO}. El número lo asigna {@link TaskNumberGenerator}. */
	public static Task create(ProjectId projectId, int number, String title, String description,
			TaskPriority priority, LocalDate dueDate, Position position, UserId reporter, Instant now) {
		Objects.requireNonNull(projectId, "projectId");
		Objects.requireNonNull(reporter, "reporter");
		if (number < 1) {
			throw new DomainException("task.number.invalid", "El número de tarea debe ser positivo");
		}
		Task task = new Task();
		task.id = TaskId.newId().value();
		task.projectId = projectId.value();
		task.number = number;
		task.title = validTitle(title);
		task.description = validDescription(description);
		task.status = TaskStatus.TODO;
		task.priority = Objects.requireNonNull(priority, "priority");
		task.position = Objects.requireNonNull(position, "position");
		task.reporterId = reporter.value();
		task.dueDate = dueDate;
		task.createdAt = Objects.requireNonNull(now, "now");
		task.updatedAt = now;
		task.registerEvent(new TaskCreated(task.id(), projectId, number, task.title, reporter, now));
		return task;
	}

	public void rename(String title, Instant now) {
		this.title = validTitle(title);
		this.updatedAt = now;
	}

	public void describe(String description, Instant now) {
		this.description = validDescription(description);
		this.updatedAt = now;
	}

	public void reprioritize(TaskPriority priority, Instant now) {
		this.priority = Objects.requireNonNull(priority, "priority");
		this.updatedAt = now;
	}

	/** {@code null} elimina la fecha límite. */
	public void reschedule(LocalDate dueDate, Instant now) {
		this.dueDate = dueDate;
		this.updatedAt = now;
	}

	/** {@code null} deja la tarea sin responsable. */
	public void assignTo(UserId assignee, UserId actor, Instant now) {
		UUID newAssignee = assignee == null ? null : assignee.value();
		if (Objects.equals(assigneeId, newAssignee)) {
			return;
		}
		UserId previous = assigneeId().orElse(null);
		this.assigneeId = newAssignee;
		this.updatedAt = now;
		registerEvent(new TaskAssigned(id(), projectId(), previous, assignee, actor, now));
	}

	/**
	 * Mueve la tarjeta a otra columna y/o posición. Reordenar dentro de la misma columna no genera eventos;
	 * cambiar de columna genera {@link TaskMoved}, y además {@link TaskCompleted} o {@link TaskReopened}
	 * al entrar o salir de {@code DONE}.
	 */
	public void moveTo(TaskStatus target, Position newPosition, UserId actor, Instant now) {
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(newPosition, "newPosition");
		TaskStatus from = status;
		if (from == target && position.equals(newPosition)) {
			return;
		}
		status = target;
		position = newPosition;
		updatedAt = now;
		if (from == target) {
			return;
		}
		registerEvent(new TaskMoved(id(), projectId(), from, target, actor, now));
		if (target == TaskStatus.DONE) {
			completedAt = now;
			registerEvent(new TaskCompleted(id(), projectId(), actor, now));
		}
		else if (from == TaskStatus.DONE) {
			completedAt = null;
			registerEvent(new TaskReopened(id(), projectId(), actor, now));
		}
	}

	/**
	 * Registra el evento de borrado. El borrado lo hace el repositorio; este método solo deja
	 * constancia de quién lo hizo, con el número y el título que tenía la tarea.
	 */
	public void markDeleted(UserId actor, Instant now) {
		registerEvent(new TaskDeleted(id(), projectId(), number, title, Objects.requireNonNull(actor, "actor"), now));
	}

	/** Comprueba que el cliente trabaja sobre la versión actual (bloqueo optimista explícito). */
	public void ensureVersion(long expectedVersion) {
		if (expectedVersion != version()) {
			throw new ConcurrencyConflictException("La tarea", expectedVersion, version());
		}
	}

	public boolean isOverdue(LocalDate today) {
		return dueDate != null && status != TaskStatus.DONE && dueDate.isBefore(today);
	}

	public TaskKey keyIn(String projectKey) {
		return new TaskKey(projectKey, number);
	}

	private static String validTitle(String title) {
		return Validations.requireText(title, TITLE_MAX, "task.title.invalid",
				"El título es obligatorio y admite como máximo " + TITLE_MAX + " caracteres");
	}

	private static String validDescription(String description) {
		return Validations.optionalText(description, DESCRIPTION_MAX, "task.description.invalid",
				"La descripción admite como máximo " + DESCRIPTION_MAX + " caracteres");
	}

	public TaskId id() {
		return new TaskId(id);
	}

	public ProjectId projectId() {
		return new ProjectId(projectId);
	}

	public int number() {
		return number;
	}

	public String title() {
		return title;
	}

	public Optional<String> description() {
		return Optional.ofNullable(description);
	}

	public TaskStatus status() {
		return status;
	}

	public TaskPriority priority() {
		return priority;
	}

	public Position position() {
		return position;
	}

	public Optional<UserId> assigneeId() {
		return Optional.ofNullable(assigneeId).map(UserId::new);
	}

	public UserId reporterId() {
		return new UserId(reporterId);
	}

	public Optional<LocalDate> dueDate() {
		return Optional.ofNullable(dueDate);
	}

	public Optional<Instant> completedAt() {
		return Optional.ofNullable(completedAt);
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Instant updatedAt() {
		return updatedAt;
	}

	public long version() {
		return lockVersion == null ? 0 : lockVersion;
	}

	@Override
	public boolean equals(Object other) {
		return this == other || (other instanceof Task t && id != null && id.equals(t.id));
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(id);
	}

}

package com.tasknexus.analytics.application;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.tasknexus.analytics.domain.ActivityAction;
import com.tasknexus.analytics.domain.ActivityEntry;
import com.tasknexus.analytics.domain.ActivityEntry.TaskSnapshot;
import com.tasknexus.projects.events.MemberAdded;
import com.tasknexus.projects.events.MemberRemoved;
import com.tasknexus.projects.events.MemberRoleChanged;
import com.tasknexus.projects.events.OwnershipTransferred;
import com.tasknexus.projects.events.ProjectArchived;
import com.tasknexus.projects.events.ProjectCreated;
import com.tasknexus.projects.events.ProjectRestored;
import com.tasknexus.work.TaskDirectory;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.events.CommentAdded;
import com.tasknexus.work.events.TaskAssigned;
import com.tasknexus.work.events.TaskCreated;
import com.tasknexus.work.events.TaskDeleted;
import com.tasknexus.work.events.TaskMoved;

/**
 * Convierte los eventos de projects y work en entradas del historial.
 * <p>
 * Cada método es un {@code @ApplicationModuleListener}: se ejecuta de forma asíncrona, en su propia
 * transacción, después de que se confirme el cambio que produjo el evento. Spring Modulith guarda el
 * evento en {@code event_publication} hasta que el listener termina, así que no se pierde si la
 * aplicación cae entretanto. {@code TaskCompleted} y {@code TaskReopened} no se registran porque ya
 * los cubre {@code TaskMoved}.
 */
@Component
class ActivityRecorder {

	private final ActivityLog log;

	private final TaskDirectory tasks;

	ActivityRecorder(ActivityLog log, TaskDirectory tasks) {
		this.log = log;
		this.tasks = tasks;
	}

	@ApplicationModuleListener
	void on(ProjectCreated event) {
		log.append(ActivityEntry.of(event.projectId(), ActivityAction.PROJECT_CREATED, event.ownerId(),
				event.occurredAt()));
	}

	@ApplicationModuleListener
	void on(ProjectArchived event) {
		log.append(ActivityEntry.of(event.projectId(), ActivityAction.PROJECT_ARCHIVED, event.actorId(),
				event.occurredAt()));
	}

	@ApplicationModuleListener
	void on(ProjectRestored event) {
		log.append(ActivityEntry.of(event.projectId(), ActivityAction.PROJECT_RESTORED, event.actorId(),
				event.occurredAt()));
	}

	@ApplicationModuleListener
	void on(MemberAdded event) {
		log.append(ActivityEntry.of(event.projectId(), ActivityAction.MEMBER_ADDED, event.actorId(), event.occurredAt())
			.withSubject(event.memberId())
			.withChange(null, event.role()));
	}

	@ApplicationModuleListener
	void on(MemberRemoved event) {
		log.append(
				ActivityEntry.of(event.projectId(), ActivityAction.MEMBER_REMOVED, event.actorId(), event.occurredAt())
					.withSubject(event.memberId()));
	}

	@ApplicationModuleListener
	void on(MemberRoleChanged event) {
		log.append(ActivityEntry
			.of(event.projectId(), ActivityAction.MEMBER_ROLE_CHANGED, event.actorId(), event.occurredAt())
			.withSubject(event.memberId())
			.withChange(event.previousRole(), event.newRole()));
	}

	@ApplicationModuleListener
	void on(OwnershipTransferred event) {
		log.append(ActivityEntry
			.of(event.projectId(), ActivityAction.OWNERSHIP_TRANSFERRED, event.actorId(), event.occurredAt())
			.withSubject(event.newOwnerId()));
	}

	@ApplicationModuleListener
	void on(TaskCreated event) {
		log.append(
				ActivityEntry.of(event.projectId(), ActivityAction.TASK_CREATED, event.reporterId(), event.occurredAt())
					.withTask(new TaskSnapshot(event.taskId(), event.number(), event.title())));
	}

	@ApplicationModuleListener
	void on(TaskMoved event) {
		log.append(ActivityEntry.of(event.projectId(), ActivityAction.TASK_MOVED, event.actorId(), event.occurredAt())
			.withTask(snapshot(event.taskId()))
			.withChange(event.from(), event.to()));
	}

	@ApplicationModuleListener
	void on(TaskAssigned event) {
		log.append(
				ActivityEntry.of(event.projectId(), ActivityAction.TASK_ASSIGNED, event.actorId(), event.occurredAt())
					.withTask(snapshot(event.taskId()))
					.withSubject(event.newAssigneeId()));
	}

	@ApplicationModuleListener
	void on(TaskDeleted event) {
		log.append(ActivityEntry.of(event.projectId(), ActivityAction.TASK_DELETED, event.actorId(), event.occurredAt())
			.withTask(new TaskSnapshot(event.taskId(), event.number(), event.title())));
	}

	/** El evento no lleva el proyecto: se obtiene de la tarea. Si ya se borró, no hay dónde registrarlo. */
	@ApplicationModuleListener
	void on(CommentAdded event) {
		tasks.find(event.taskId())
			.ifPresent(task -> log.append(ActivityEntry
				.of(task.projectId(), ActivityAction.COMMENT_ADDED, event.authorId(), event.occurredAt())
				.withTask(new TaskSnapshot(task.id(), task.number(), task.title()))));
	}

	private TaskSnapshot snapshot(TaskId id) {
		return tasks.find(id)
			.map(task -> new TaskSnapshot(id, task.number(), task.title()))
			.orElseGet(() -> new TaskSnapshot(id, null, null));
	}

}

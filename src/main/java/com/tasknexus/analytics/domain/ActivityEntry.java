package com.tasknexus.analytics.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.Uuids;
import com.tasknexus.work.TaskId;

/**
 * Una entrada del historial de un proyecto: quién hizo qué y cuándo. Es inmutable: el historial
 * solo crece.
 *
 * @param task datos de la tarea en el momento del cambio, o {@code null} si la entrada no es de una tarea
 * @param subject miembro o responsable afectado (p. ej. a quién se añadió o asignó), o {@code null}
 * @param from valor anterior (estado de la tarea o rol), si aplica
 * @param to valor nuevo (estado de la tarea o rol), si aplica
 */
public record ActivityEntry(UUID id, ProjectId projectId, ActivityAction action, UserId actor, TaskSnapshot task,
		UserId subject, String from, String to, Instant occurredAt) {

	/** Número y título de la tarea; {@code number} y {@code title} faltan si ya se había borrado. */
	public record TaskSnapshot(TaskId id, Integer number, String title) {

		public TaskSnapshot {
			Objects.requireNonNull(id, "id");
		}

	}

	public ActivityEntry {
		Objects.requireNonNull(id, "id");
		Objects.requireNonNull(projectId, "projectId");
		Objects.requireNonNull(action, "action");
		Objects.requireNonNull(actor, "actor");
		Objects.requireNonNull(occurredAt, "occurredAt");
	}

	public static ActivityEntry of(ProjectId projectId, ActivityAction action, UserId actor, Instant occurredAt) {
		return new ActivityEntry(Uuids.v7(), projectId, action, actor, null, null, null, null, occurredAt);
	}

	public ActivityEntry withTask(TaskSnapshot snapshot) {
		return new ActivityEntry(id, projectId, action, actor, snapshot, subject, from, to, occurredAt);
	}

	public ActivityEntry withSubject(UserId user) {
		return new ActivityEntry(id, projectId, action, actor, task, user, from, to, occurredAt);
	}

	public ActivityEntry withChange(Object previous, Object current) {
		return new ActivityEntry(id, projectId, action, actor, task, subject, text(previous), text(current),
				occurredAt);
	}

	private static String text(Object value) {
		return value == null ? null : value.toString();
	}

}

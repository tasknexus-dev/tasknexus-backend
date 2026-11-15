package com.tasknexus.work.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.DomainEvent;
import com.tasknexus.work.TaskId;

/** La tarea se ha borrado. Lleva su número y título porque después ya no se pueden consultar. */
public record TaskDeleted(TaskId taskId, ProjectId projectId, int number, String title, UserId actorId, Instant occurredAt) implements DomainEvent {
}

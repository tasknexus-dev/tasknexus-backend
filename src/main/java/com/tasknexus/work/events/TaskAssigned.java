package com.tasknexus.work.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.DomainEvent;
import com.tasknexus.work.TaskId;

/** {@code previousAssigneeId} o {@code newAssigneeId} son {@code null} si la tarea no tenía o deja de tener responsable. */
public record TaskAssigned(TaskId taskId, ProjectId projectId, UserId previousAssigneeId, UserId newAssigneeId, UserId actorId, Instant occurredAt) implements DomainEvent {
}

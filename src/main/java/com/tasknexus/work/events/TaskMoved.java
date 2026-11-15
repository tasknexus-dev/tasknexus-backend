package com.tasknexus.work.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.DomainEvent;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskStatus;

public record TaskMoved(TaskId taskId, ProjectId projectId, TaskStatus from, TaskStatus to, UserId actorId, Instant occurredAt) implements DomainEvent {
}

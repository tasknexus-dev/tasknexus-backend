package com.tasknexus.work.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.DomainEvent;
import com.tasknexus.work.TaskId;

public record TaskCompleted(TaskId taskId, ProjectId projectId, UserId actorId, Instant occurredAt) implements DomainEvent {
}

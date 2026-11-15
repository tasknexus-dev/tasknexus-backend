package com.tasknexus.work.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.DomainEvent;
import com.tasknexus.work.TaskId;

public record TaskCreated(TaskId taskId, ProjectId projectId, int number, String title, UserId reporterId, Instant occurredAt) implements DomainEvent {
}

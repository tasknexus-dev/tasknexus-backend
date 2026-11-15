package com.tasknexus.projects.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.DomainEvent;

public record ProjectCreated(ProjectId projectId, String key, String name, UserId ownerId, Instant occurredAt) implements DomainEvent {
}

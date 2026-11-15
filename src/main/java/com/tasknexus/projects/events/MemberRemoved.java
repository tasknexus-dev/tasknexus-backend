package com.tasknexus.projects.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.DomainEvent;

public record MemberRemoved(ProjectId projectId, UserId memberId, UserId actorId, Instant occurredAt) implements DomainEvent {
}

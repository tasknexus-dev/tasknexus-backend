package com.tasknexus.projects.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.ProjectRole;
import com.tasknexus.shared.domain.DomainEvent;

public record MemberAdded(ProjectId projectId, UserId memberId, ProjectRole role, UserId actorId, Instant occurredAt) implements DomainEvent {
}

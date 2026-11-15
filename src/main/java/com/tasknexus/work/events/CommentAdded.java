package com.tasknexus.work.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.shared.domain.DomainEvent;
import com.tasknexus.work.CommentId;
import com.tasknexus.work.TaskId;

public record CommentAdded(CommentId commentId, TaskId taskId, UserId authorId, Instant occurredAt) implements DomainEvent {
}

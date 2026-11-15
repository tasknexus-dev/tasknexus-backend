package com.tasknexus.identity.events;

import java.time.Instant;

import com.tasknexus.identity.UserId;
import com.tasknexus.shared.domain.DomainEvent;

public record UserRegistered(UserId userId, String name, String email, Instant occurredAt) implements DomainEvent {
}

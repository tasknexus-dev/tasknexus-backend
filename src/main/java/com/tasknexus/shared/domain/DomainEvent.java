package com.tasknexus.shared.domain;

import java.time.Instant;

/** Algo relevante para el negocio que ya ocurrió. Los eventos son inmutables. */
public interface DomainEvent {

	Instant occurredAt();

}

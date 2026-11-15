package com.tasknexus.shared.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Base de todos los agregados: acumula los eventos de dominio que produce cada operación.
 * La capa de aplicación los recoge con {@link #pullDomainEvents()} y los publica tras guardar.
 * <p>
 * El campo es {@code transient}, así que JPA lo ignora y el dominio no depende de Spring.
 */
public abstract class AggregateRoot {

	private transient List<DomainEvent> domainEvents = new ArrayList<>();

	protected void registerEvent(DomainEvent event) {
		events().add(Objects.requireNonNull(event, "event"));
	}

	/** Devuelve los eventos pendientes y los elimina del agregado. */
	public List<DomainEvent> pullDomainEvents() {
		List<DomainEvent> pending = List.copyOf(events());
		events().clear();
		return pending;
	}

	/** Devuelve los eventos pendientes sin eliminarlos (útil en pruebas). */
	public List<DomainEvent> peekDomainEvents() {
		return List.copyOf(events());
	}

	private List<DomainEvent> events() {
		if (domainEvents == null) {
			domainEvents = new ArrayList<>();
		}
		return domainEvents;
	}

}

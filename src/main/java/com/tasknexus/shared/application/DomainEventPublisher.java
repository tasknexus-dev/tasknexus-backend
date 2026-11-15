package com.tasknexus.shared.application;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.tasknexus.shared.domain.AggregateRoot;

/**
 * Publica como eventos de Spring los eventos de dominio acumulados en un agregado.
 * Los casos de uso lo llaman después de guardar, dentro de la misma transacción, para que los
 * listeners transaccionales ({@code @TransactionalEventListener}) se ejecuten solo si se confirma.
 */
@Component
public class DomainEventPublisher {

	private final ApplicationEventPublisher publisher;

	DomainEventPublisher(ApplicationEventPublisher publisher) {
		this.publisher = publisher;
	}

	public void publishFrom(AggregateRoot aggregate) {
		aggregate.pullDomainEvents().forEach(publisher::publishEvent);
	}

}

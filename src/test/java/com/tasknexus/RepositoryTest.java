package com.tasknexus;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

/**
 * Prueba de persistencia: solo la capa JPA + Flyway contra un PostgreSQL 18 real (Testcontainers).
 * Cada prueba corre en una transacción que se deshace al terminar.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@DataJpaTest
@Import(TestcontainersConfiguration.class)
public @interface RepositoryTest {
}

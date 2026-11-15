package com.tasknexus.projects.application;

import java.time.Instant;
import java.util.UUID;

import com.tasknexus.projects.ProjectRole;
import com.tasknexus.projects.domain.ProjectKey;

/** Fila del listado «mis proyectos». La construye directamente la consulta JPQL (CQRS ligero). */
public record ProjectSummary(UUID id, ProjectKey key, String name, String description, boolean archived,
		ProjectRole myRole, long memberCount, Instant updatedAt) {
}

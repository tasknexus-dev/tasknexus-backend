package com.tasknexus.projects.application;

import java.util.List;
import java.util.Optional;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;

/** Puerto de consultas de lectura que no necesitan cargar agregados completos. */
public interface ProjectReadModel {

	/** Proyectos de los que el usuario es miembro, ordenados por nombre. */
	List<ProjectSummary> summariesFor(UserId user, boolean archived);

	/** Vacío si el proyecto no existe o el usuario no es miembro. */
	Optional<MembershipRow> membershipOf(ProjectId projectId, UserId user);

}

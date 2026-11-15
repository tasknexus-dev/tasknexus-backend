package com.tasknexus.projects.application;

import java.util.List;

import com.tasknexus.identity.UserId;

/** Puerto de consultas de lectura que no necesitan cargar agregados completos. */
public interface ProjectReadModel {

	/** Proyectos de los que el usuario es miembro, ordenados por nombre. */
	List<ProjectSummary> summariesFor(UserId user, boolean archived);

}

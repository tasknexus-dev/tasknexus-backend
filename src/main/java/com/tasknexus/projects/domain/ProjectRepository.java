package com.tasknexus.projects.domain;

import java.util.Optional;

import com.tasknexus.projects.ProjectId;

/** Puerto de persistencia del agregado Project. */
public interface ProjectRepository {

	Project save(Project project);

	/** Para leer el proyecto (p. ej. comprobar permisos) sin intención de modificarlo. */
	Optional<Project> findById(ProjectId id);

	/**
	 * Para modificar el proyecto: al confirmar la transacción se incrementa su versión aunque solo
	 * cambien sus miembros, así dos cambios simultáneos sobre el mismo agregado se detectan como conflicto.
	 */
	Optional<Project> findByIdForUpdate(ProjectId id);

	boolean existsByKey(ProjectKey key);

	void delete(Project project);

}

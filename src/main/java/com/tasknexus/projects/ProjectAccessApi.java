package com.tasknexus.projects;

import java.util.Optional;

import com.tasknexus.identity.UserId;

/**
 * API pública de projects para otros contextos: pertenencia, rol y estado de un proyecto, sin
 * exponer el agregado {@code Project}.
 */
public interface ProjectAccessApi {

	/** Vacío si el proyecto no existe o el usuario no es miembro (se debe responder 404). */
	Optional<ProjectAccess> accessOf(ProjectId projectId, UserId userId);

	default boolean isMember(ProjectId projectId, UserId userId) {
		return accessOf(projectId, userId).isPresent();
	}

}

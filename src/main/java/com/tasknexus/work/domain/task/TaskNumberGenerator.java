package com.tasknexus.work.domain.task;

import com.tasknexus.projects.ProjectId;

/**
 * Servicio de dominio: asigna el siguiente número de tarea de un proyecto (1, 2, 3…).
 * Debe ser seguro ante creaciones simultáneas.
 */
public interface TaskNumberGenerator {

	int nextNumber(ProjectId projectId);

}

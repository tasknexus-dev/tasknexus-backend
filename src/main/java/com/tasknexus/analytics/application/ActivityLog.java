package com.tasknexus.analytics.application;

import java.util.Optional;

import com.tasknexus.analytics.domain.ActivityEntry;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.application.PageResult;
import com.tasknexus.work.TaskId;

/** Puerto de persistencia del historial. */
public interface ActivityLog {

	/** Si el proyecto ya no existe (se borró antes de procesar el evento), no guarda nada. */
	void append(ActivityEntry entry);

	/** Lo más reciente primero. Con {@code task}, solo las entradas de esa tarea. */
	PageResult<ActivityEntry> page(ProjectId projectId, Optional<TaskId> task, int page, int size);

}

package com.tasknexus.work.domain.task;

import java.util.Optional;

import com.tasknexus.projects.ProjectId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskStatus;

/** Puerto de persistencia del agregado Task. */
public interface TaskRepository {

	Task save(Task task);

	Optional<Task> findById(TaskId id);

	void delete(Task task);

	/** Posición de la última tarjeta de una columna (vacío si la columna no tiene tareas). */
	Optional<Position> findLastPosition(ProjectId projectId, TaskStatus status);

}

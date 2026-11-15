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

	/**
	 * Renumera las posiciones de una columna (1024, 2048…) manteniendo el orden, cuando ya no quedan
	 * decimales entre dos tarjetas. No cambia la versión de las tareas, y vacía el contexto de
	 * persistencia: las tareas cargadas antes hay que volver a leerlas.
	 */
	void rebalanceColumn(ProjectId projectId, TaskStatus status);

}

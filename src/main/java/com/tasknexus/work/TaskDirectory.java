package com.tasknexus.work;

import java.util.Optional;

/**
 * API pública de work para consultar tareas desde otros contextos, sin exponer el agregado
 * {@code Task}. No comprueba permisos: quien la usa ya debe haberlos comprobado.
 */
public interface TaskDirectory {

	/** Vacío si la tarea no existe (o se ha borrado). */
	Optional<TaskRef> find(TaskId id);

}

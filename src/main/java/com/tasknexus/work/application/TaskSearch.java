package com.tasknexus.work.application;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.application.PageResult;
import com.tasknexus.work.TaskPriority;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.domain.task.Task;

/** Puerto de consultas de lectura de tareas (tablero y listado con filtros). */
public interface TaskSearch {

	/** Todas las tareas del proyecto, ordenadas por columna y posición. */
	List<Task> board(ProjectId projectId);

	PageResult<Task> search(Filter filter, Sort sort, int page, int size);

	/**
	 * Filtros del listado. Los conjuntos vacíos no filtran. {@code text} busca en el título y, si
	 * parece un código ({@code 42} o {@code TN-42}), también por número.
	 */
	record Filter(ProjectId projectId, Set<TaskStatus> statuses, Set<TaskPriority> priorities, UserId assignee,
			boolean unassigned, String text) {

		public Filter {
			statuses = statuses == null ? Set.of() : Set.copyOf(statuses);
			priorities = priorities == null ? Set.of() : Set.copyOf(priorities);
			text = text == null || text.isBlank() ? null : text.strip();
		}
	}

	record Sort(Field field, boolean ascending) {

		public static final Sort DEFAULT = new Sort(Field.UPDATED_AT, false);

		/** {@code "dueDate,asc"} → campo y dirección. */
		public static Sort parse(String value) {
			String[] parts = value.split(",", 2);
			Field field = switch (parts[0]) {
				case "createdAt" -> Field.CREATED_AT;
				case "updatedAt" -> Field.UPDATED_AT;
				case "dueDate" -> Field.DUE_DATE;
				case "priority" -> Field.PRIORITY;
				case "number" -> Field.NUMBER;
				case "title" -> Field.TITLE;
				default -> throw new IllegalArgumentException("Campo de orden no válido: " + parts[0]);
			};
			boolean ascending = parts.length < 2 || !"desc".equals(parts[1].toLowerCase(Locale.ROOT));
			return new Sort(field, ascending);
		}
	}

	enum Field {

		CREATED_AT, UPDATED_AT, DUE_DATE, PRIORITY, NUMBER, TITLE

	}

}

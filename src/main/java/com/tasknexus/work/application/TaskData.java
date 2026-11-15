package com.tasknexus.work.application;

import java.time.LocalDate;

import com.tasknexus.identity.UserId;
import com.tasknexus.work.TaskPriority;

/** Campos editables de una tarea. {@code assignee} y {@code dueDate} pueden ser {@code null}. */
public record TaskData(String title, String description, TaskPriority priority, LocalDate dueDate,
		UserId assignee) {
}

package com.tasknexus.work.application;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.work.TaskDirectory;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskRef;
import com.tasknexus.work.domain.task.TaskRepository;

@Service
@Transactional(readOnly = true)
class TaskDirectoryService implements TaskDirectory {

	private final TaskRepository tasks;

	TaskDirectoryService(TaskRepository tasks) {
		this.tasks = tasks;
	}

	@Override
	public Optional<TaskRef> find(TaskId id) {
		return tasks.findById(id).map(task -> new TaskRef(task.id(), task.projectId(), task.number(), task.title()));
	}

}

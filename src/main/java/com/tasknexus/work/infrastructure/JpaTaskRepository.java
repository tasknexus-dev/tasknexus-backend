package com.tasknexus.work.infrastructure;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.tasknexus.projects.ProjectId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.domain.task.Position;
import com.tasknexus.work.domain.task.Task;
import com.tasknexus.work.domain.task.TaskRepository;

/** Adaptador JPA del puerto {@link TaskRepository}. */
interface JpaTaskRepository extends Repository<Task, UUID>, TaskRepository {

	Optional<Task> findById(UUID id);

	Optional<Task> findFirstByProjectIdAndStatusOrderByPositionDesc(UUID projectId, TaskStatus status);

	@Override
	default Optional<Task> findById(TaskId id) {
		return findById(id.value());
	}

	@Override
	default Optional<Position> findLastPosition(ProjectId projectId, TaskStatus status) {
		return findFirstByProjectIdAndStatusOrderByPositionDesc(projectId.value(), status).map(Task::position);
	}

}

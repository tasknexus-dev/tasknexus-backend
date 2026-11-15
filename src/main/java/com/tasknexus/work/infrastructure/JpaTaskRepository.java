package com.tasknexus.work.infrastructure;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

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

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(nativeQuery = true, value = """
			UPDATE tasks t SET position = ranked.rn * 1024
			FROM (SELECT id, row_number() OVER (ORDER BY position, id) AS rn
			      FROM tasks WHERE project_id = :projectId AND status = :status) ranked
			WHERE t.id = ranked.id
			""")
	int renumberPositions(@Param("projectId") UUID projectId, @Param("status") String status);

	@Override
	default void rebalanceColumn(ProjectId projectId, TaskStatus status) {
		renumberPositions(projectId.value(), status.name());
	}

	@Override
	default Optional<Task> findById(TaskId id) {
		return findById(id.value());
	}

	@Override
	default Optional<Position> findLastPosition(ProjectId projectId, TaskStatus status) {
		return findFirstByProjectIdAndStatusOrderByPositionDesc(projectId.value(), status).map(Task::position);
	}

}

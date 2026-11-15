package com.tasknexus.work.domain.comment;

import java.util.List;
import java.util.Optional;

import com.tasknexus.work.CommentId;
import com.tasknexus.work.TaskId;

/** Puerto de persistencia del agregado Comment. */
public interface CommentRepository {

	Comment save(Comment comment);

	Optional<Comment> findById(CommentId id);

	/** Comentarios de una tarea, del más antiguo al más reciente. */
	List<Comment> findByTask(TaskId taskId);

	void delete(Comment comment);

}

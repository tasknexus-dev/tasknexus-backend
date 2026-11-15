package com.tasknexus.work.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.tasknexus.work.CommentId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.domain.comment.Comment;
import com.tasknexus.work.domain.comment.CommentRepository;

/** Adaptador JPA del puerto {@link CommentRepository}. */
interface JpaCommentRepository extends Repository<Comment, UUID>, CommentRepository {

	Optional<Comment> findById(UUID id);

	@Override
	default Optional<Comment> findById(CommentId id) {
		return findById(id.value());
	}

	List<Comment> findByTaskIdOrderByCreatedAtAscIdAsc(UUID taskId);

	@Override
	default List<Comment> findByTask(TaskId taskId) {
		return findByTaskIdOrderByCreatedAtAscIdAsc(taskId.value());
	}

}

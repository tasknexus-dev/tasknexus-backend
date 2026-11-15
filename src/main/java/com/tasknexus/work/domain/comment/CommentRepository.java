package com.tasknexus.work.domain.comment;

import java.util.Optional;

import com.tasknexus.work.CommentId;

/** Puerto de persistencia del agregado Comment. */
public interface CommentRepository {

	Comment save(Comment comment);

	Optional<Comment> findById(CommentId id);

	void delete(Comment comment);

}

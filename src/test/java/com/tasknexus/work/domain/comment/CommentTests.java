package com.tasknexus.work.domain.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.tasknexus.identity.UserId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.events.CommentAdded;

class CommentTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	private final TaskId taskId = TaskId.newId();

	private final UserId author = UserId.newId();

	@Test
	void postEmitsCommentAdded() {
		Comment comment = Comment.post(taskId, author, " Listo para revisión ", NOW);

		assertThat(comment.content()).isEqualTo("Listo para revisión");
		assertThat(comment.isEdited()).isFalse();
		assertThat(comment.peekDomainEvents()).singleElement()
			.isEqualTo(new CommentAdded(comment.id(), taskId, author, NOW));
	}

	@Test
	void onlyAuthorCanEdit() {
		Comment comment = Comment.post(taskId, author, "Hola", NOW);

		assertThatThrownBy(() -> comment.edit("Otro", UserId.newId(), NOW)).extracting("code")
			.isEqualTo("comment.not-author");

		comment.edit("Hola, equipo", author, NOW.plusSeconds(5));
		assertThat(comment.content()).isEqualTo("Hola, equipo");
		assertThat(comment.isEdited()).isTrue();
	}

	@Test
	void ensureVersionRejectsStaleCopies() {
		Comment comment = Comment.post(taskId, author, "Hola", NOW);

		comment.ensureVersion(0);
		assertThatThrownBy(() -> comment.ensureVersion(3)).extracting("code").isEqualTo("concurrency.conflict");
	}

	@Test
	void contentIsRequired() {
		assertThatThrownBy(() -> Comment.post(taskId, author, "   ", NOW)).extracting("code")
			.isEqualTo("comment.content.invalid");
	}

}

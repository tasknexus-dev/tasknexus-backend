package com.tasknexus.work.domain.comment;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import com.tasknexus.identity.UserId;
import com.tasknexus.shared.domain.AggregateRoot;
import com.tasknexus.shared.domain.ConcurrencyConflictException;
import com.tasknexus.shared.domain.DomainException;
import com.tasknexus.shared.domain.Validations;
import com.tasknexus.work.CommentId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.events.CommentAdded;

/**
 * Agregado Comment. Es independiente de Task (una tarea puede acumular cientos de comentarios)
 * y la referencia solo por ID. Solo su autor puede editarlo.
 */
@Entity
@Table(name = "comments")
public class Comment extends AggregateRoot {

	public static final int CONTENT_MAX = 5000;

	@Id
	private UUID id;

	@Column(name = "task_id", nullable = false, updatable = false)
	private UUID taskId;

	@Column(name = "author_id", nullable = false, updatable = false)
	private UUID authorId;

	@Column(nullable = false, length = CONTENT_MAX)
	private String content;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	// No se llama "version": Spring Data leería el método version() (0 si es nulo) y trataría
	// la entidad nueva como existente, haciendo merge en lugar de persist.
	@Version
	@Column(name = "version")
	private Long lockVersion;

	protected Comment() {
		// requerido por JPA
	}

	public static Comment post(TaskId taskId, UserId author, String content, Instant now) {
		Objects.requireNonNull(taskId, "taskId");
		Objects.requireNonNull(author, "author");
		Comment comment = new Comment();
		comment.id = CommentId.newId().value();
		comment.taskId = taskId.value();
		comment.authorId = author.value();
		comment.content = validContent(content);
		comment.createdAt = Objects.requireNonNull(now, "now");
		comment.updatedAt = now;
		comment.registerEvent(new CommentAdded(comment.id(), taskId, author, now));
		return comment;
	}

	public void edit(String newContent, UserId editor, Instant now) {
		if (!isAuthoredBy(editor)) {
			throw new DomainException("comment.not-author", "Solo el autor puede editar el comentario");
		}
		this.content = validContent(newContent);
		this.updatedAt = now;
	}

	/** Comprueba que el cliente trabaja sobre la versión actual (bloqueo optimista explícito). */
	public void ensureVersion(long expectedVersion) {
		if (expectedVersion != version()) {
			throw new ConcurrencyConflictException("El comentario", expectedVersion, version());
		}
	}

	public boolean isAuthoredBy(UserId user) {
		return user != null && authorId.equals(user.value());
	}

	public boolean isEdited() {
		return !updatedAt.equals(createdAt);
	}

	private static String validContent(String content) {
		return Validations.requireText(content, CONTENT_MAX, "comment.content.invalid",
				"El comentario no puede estar vacío y admite como máximo " + CONTENT_MAX + " caracteres");
	}

	public CommentId id() {
		return new CommentId(id);
	}

	public TaskId taskId() {
		return new TaskId(taskId);
	}

	public UserId authorId() {
		return new UserId(authorId);
	}

	public String content() {
		return content;
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Instant updatedAt() {
		return updatedAt;
	}

	public long version() {
		return lockVersion == null ? 0 : lockVersion;
	}

	@Override
	public boolean equals(Object other) {
		return this == other || (other instanceof Comment c && id != null && id.equals(c.id));
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(id);
	}

}

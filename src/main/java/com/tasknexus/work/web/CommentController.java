package com.tasknexus.work.web;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tasknexus.identity.CurrentUser;
import com.tasknexus.identity.UserId;
import com.tasknexus.work.CommentId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.application.CommentQueries;
import com.tasknexus.work.application.CommentQueries.CommentView;
import com.tasknexus.work.application.CommentService;
import com.tasknexus.work.domain.comment.Comment;
import com.tasknexus.work.web.TaskDtos.UserRef;

/** Comentarios de una tarea. */
@RestController
@RequestMapping("/api/v1")
class CommentController {

	private final CommentService service;

	private final CommentQueries queries;

	CommentController(CommentService service, CommentQueries queries) {
		this.service = service;
		this.queries = queries;
	}

	@GetMapping("/tasks/{taskId}/comments")
	List<CommentResponse> list(@CurrentUser UserId me, @PathVariable UUID taskId) {
		return queries.ofTask(me, new TaskId(taskId)).stream().map(CommentResponse::from).toList();
	}

	@PostMapping("/tasks/{taskId}/comments")
	ResponseEntity<CommentResponse> add(@CurrentUser UserId me, @PathVariable UUID taskId,
			@Valid @RequestBody CommentRequest request) {
		CommentId id = service.add(me, new TaskId(taskId), request.content());
		return ResponseEntity.created(URI.create("/api/v1/comments/" + id))
			.body(CommentResponse.from(queries.get(me, id)));
	}

	@PutMapping("/comments/{commentId}")
	CommentResponse edit(@CurrentUser UserId me, @PathVariable UUID commentId,
			@Valid @RequestBody EditCommentRequest request) {
		CommentId id = new CommentId(commentId);
		service.edit(me, id, request.content(), request.version());
		return CommentResponse.from(queries.get(me, id));
	}

	@DeleteMapping("/comments/{commentId}")
	ResponseEntity<Void> delete(@CurrentUser UserId me, @PathVariable UUID commentId) {
		service.delete(me, new CommentId(commentId));
		return ResponseEntity.noContent().build();
	}

	private static final String CONTENT_REQUIRED = "Escribe el comentario";

	private static final String CONTENT_TOO_LONG = "El comentario admite como máximo " + Comment.CONTENT_MAX
			+ " caracteres";

	record CommentRequest(@NotBlank(message = CONTENT_REQUIRED) @Size(max = Comment.CONTENT_MAX,
			message = CONTENT_TOO_LONG) String content) {
	}

	record EditCommentRequest(@NotBlank(message = CONTENT_REQUIRED) @Size(max = Comment.CONTENT_MAX,
			message = CONTENT_TOO_LONG) String content,
			@NotNull(message = "Falta la versión del comentario") Long version) {
	}

	record CommentResponse(UUID id, UUID taskId, UserRef author, String content, Instant createdAt,
			Instant updatedAt, boolean edited, long version, boolean canEdit, boolean canDelete) {

		static CommentResponse from(CommentView view) {
			return new CommentResponse(view.id().value(), view.taskId().value(), UserRef.from(view.author()),
					view.content(), view.createdAt(), view.updatedAt(), view.edited(), view.version(), view.canEdit(),
					view.canDelete());
		}
	}

}

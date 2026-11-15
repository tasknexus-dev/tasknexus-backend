package com.tasknexus.work.application;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectAccess;
import com.tasknexus.projects.ProjectAccessApi;
import com.tasknexus.shared.application.DomainEventPublisher;
import com.tasknexus.shared.domain.ForbiddenException;
import com.tasknexus.shared.domain.NotFoundException;
import com.tasknexus.work.CommentId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.domain.comment.Comment;
import com.tasknexus.work.domain.comment.CommentRepository;
import com.tasknexus.work.domain.task.Task;
import com.tasknexus.work.domain.task.TaskRepository;

/**
 * Casos de uso de comentarios. Comenta quien puede editar tareas (los observadores no); edita solo
 * el autor; borra el autor o un OWNER/ADMIN. Mismas respuestas que las tareas: ajeno al proyecto → 404,
 * sin permiso → 403, proyecto archivado → 422.
 */
@Service
public class CommentService {

	private final CommentRepository comments;

	private final TaskRepository tasks;

	private final ProjectAccessApi projects;

	private final DomainEventPublisher events;

	private final Clock clock;

	CommentService(CommentRepository comments, TaskRepository tasks, ProjectAccessApi projects,
			DomainEventPublisher events, Clock clock) {
		this.comments = comments;
		this.tasks = tasks;
		this.projects = projects;
		this.events = events;
		this.clock = clock;
	}

	/** AddComment. */
	@Transactional
	public CommentId add(UserId actor, TaskId taskId, String content) {
		Task task = tasks.findById(taskId).orElseThrow(TaskService::taskNotFound);
		TaskService.requireEdit(projects.accessOf(task.projectId(), actor).orElseThrow(TaskService::taskNotFound));
		Comment comment = comments.save(Comment.post(taskId, actor, content, clock.instant()));
		events.publishFrom(comment);
		return comment.id();
	}

	/** EditComment: solo el autor, con la versión que tenía al empezar a editar. */
	@Transactional
	public void edit(UserId actor, CommentId commentId, String content, long expectedVersion) {
		Comment comment = comments.findById(commentId).orElseThrow(CommentService::commentNotFound);
		TaskService.requireEdit(accessTo(comment, actor));
		if (!comment.isAuthoredBy(actor)) {
			throw new ForbiddenException("comment.not-author", "Solo el autor puede editar el comentario");
		}
		comment.ensureVersion(expectedVersion);
		comment.edit(content, actor, clock.instant());
		comments.save(comment);
	}

	/** DeleteComment: el autor o un OWNER/ADMIN. */
	@Transactional
	public void delete(UserId actor, CommentId commentId) {
		Comment comment = comments.findById(commentId).orElseThrow(CommentService::commentNotFound);
		ProjectAccess access = TaskService.requireEdit(accessTo(comment, actor));
		if (!canDelete(access, comment)) {
			throw TaskService.forbidden();
		}
		comments.delete(comment);
	}

	static boolean canEdit(ProjectAccess access, Comment comment) {
		return access.canEditTasks() && comment.isAuthoredBy(access.userId());
	}

	static boolean canDelete(ProjectAccess access, Comment comment) {
		return canEdit(access, comment) || access.canManageTasks();
	}

	/** El comentario es tan visible como su tarea: quien no es miembro del proyecto recibe 404. */
	private ProjectAccess accessTo(Comment comment, UserId actor) {
		return tasks.findById(comment.taskId())
			.flatMap(task -> projects.accessOf(task.projectId(), actor))
			.orElseThrow(CommentService::commentNotFound);
	}

	static NotFoundException commentNotFound() {
		return new NotFoundException("comment.not-found", "El comentario no existe");
	}

}

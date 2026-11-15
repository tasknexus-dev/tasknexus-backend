package com.tasknexus.work.application;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.UserDirectory;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.UserSummary;
import com.tasknexus.projects.ProjectAccess;
import com.tasknexus.projects.ProjectAccessApi;
import com.tasknexus.work.CommentId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.domain.comment.Comment;
import com.tasknexus.work.domain.comment.CommentRepository;
import com.tasknexus.work.domain.task.Task;
import com.tasknexus.work.domain.task.TaskRepository;

/** Consultas de comentarios. Los ve cualquier miembro del proyecto (también los observadores). */
@Service
@Transactional(readOnly = true)
public class CommentQueries {

	/** Un comentario con su autor y lo que el usuario actual puede hacer con él. */
	public record CommentView(CommentId id, TaskId taskId, UserSummary author, String content, Instant createdAt,
			Instant updatedAt, boolean edited, long version, boolean canEdit, boolean canDelete) {
	}

	private final CommentRepository comments;

	private final TaskRepository tasks;

	private final ProjectAccessApi projects;

	private final UserDirectory users;

	CommentQueries(CommentRepository comments, TaskRepository tasks, ProjectAccessApi projects, UserDirectory users) {
		this.comments = comments;
		this.tasks = tasks;
		this.projects = projects;
		this.users = users;
	}

	/** Del más antiguo al más reciente. */
	public List<CommentView> ofTask(UserId viewer, TaskId taskId) {
		Task task = tasks.findById(taskId).orElseThrow(TaskService::taskNotFound);
		ProjectAccess access = projects.accessOf(task.projectId(), viewer).orElseThrow(TaskService::taskNotFound);
		List<Comment> all = comments.findByTask(taskId);
		Map<UserId, UserSummary> authors = users.findAll(all.stream().map(Comment::authorId).distinct().toList());
		return all.stream().map(comment -> view(comment, access, authors)).toList();
	}

	public CommentView get(UserId viewer, CommentId commentId) {
		Comment comment = comments.findById(commentId).orElseThrow(CommentService::commentNotFound);
		ProjectAccess access = tasks.findById(comment.taskId())
			.flatMap(task -> projects.accessOf(task.projectId(), viewer))
			.orElseThrow(CommentService::commentNotFound);
		return view(comment, access, users.findAll(List.of(comment.authorId())));
	}

	private static CommentView view(Comment comment, ProjectAccess access, Map<UserId, UserSummary> authors) {
		UserSummary author = authors.getOrDefault(comment.authorId(),
				new UserSummary(comment.authorId(), "Usuario desconocido", null, null));
		return new CommentView(comment.id(), comment.taskId(), author, comment.content(), comment.createdAt(),
				comment.updatedAt(), comment.isEdited(), comment.version(), CommentService.canEdit(access, comment),
				CommentService.canDelete(access, comment));
	}

}

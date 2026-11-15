package com.tasknexus.work.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import com.tasknexus.RepositoryTest;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.domain.Email;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.domain.Project;
import com.tasknexus.projects.domain.ProjectKey;
import com.tasknexus.projects.domain.ProjectRepository;
import com.tasknexus.work.TaskPriority;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.domain.comment.Comment;
import com.tasknexus.work.domain.comment.CommentRepository;
import com.tasknexus.work.domain.task.Position;
import com.tasknexus.work.domain.task.Task;
import com.tasknexus.work.domain.task.TaskNumberGenerator;
import com.tasknexus.work.domain.task.TaskRepository;

@RepositoryTest
@Import(PostgresTaskNumberGenerator.class)
class WorkRepositoryTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	@Autowired
	private TaskRepository tasks;

	@Autowired
	private CommentRepository comments;

	@Autowired
	private TaskNumberGenerator numbers;

	@Autowired
	private UserRepository users;

	@Autowired
	private ProjectRepository projects;

	@Autowired
	private EntityManager entityManager;

	private UserId reporter;

	private ProjectId projectId;

	@BeforeEach
	void createProject() {
		reporter = users.save(User.register("Ana", new Email("ana@example.com"), "hash", NOW)).id();
		projectId = projects.save(Project.create(new ProjectKey("TN"), "TaskNexus", null, reporter, NOW)).id();
		entityManager.flush();
	}

	private Task newTask(String title, Position position) {
		return Task.create(projectId, numbers.nextNumber(projectId), title, null, TaskPriority.MEDIUM, null, position,
				reporter, NOW);
	}

	@Test
	void taskNumbersAreSequentialPerProject() {
		ProjectId other = projects.save(Project.create(new ProjectKey("WEB"), "Web", null, reporter, NOW)).id();
		entityManager.flush();

		assertThat(numbers.nextNumber(projectId)).isEqualTo(1);
		assertThat(numbers.nextNumber(projectId)).isEqualTo(2);
		assertThat(numbers.nextNumber(other)).isEqualTo(1);
		assertThat(numbers.nextNumber(projectId)).isEqualTo(3);
	}

	@Test
	void persistsTaskStateAcrossReload() {
		Task task = newTask("Diseñar login", Position.first());
		task.assignTo(reporter, reporter, NOW);
		task.reschedule(LocalDate.of(2026, 11, 30), NOW);
		task.moveTo(TaskStatus.DONE, Position.of("1536.5"), reporter, NOW);
		tasks.save(task);
		entityManager.flush();
		entityManager.clear();

		Task found = tasks.findById(task.id()).orElseThrow();
		assertThat(found.number()).isEqualTo(1);
		assertThat(found.status()).isEqualTo(TaskStatus.DONE);
		assertThat(found.completedAt()).contains(NOW);
		assertThat(found.position()).isEqualTo(Position.of("1536.5"));
		assertThat(found.assigneeId()).contains(reporter);
		assertThat(found.dueDate()).contains(LocalDate.of(2026, 11, 30));
		assertThat(found.version()).isZero();
	}

	@Test
	void findsLastPositionOfAColumn() {
		assertThat(tasks.findLastPosition(projectId, TaskStatus.TODO)).isEmpty();

		tasks.save(newTask("A", Position.of("1024")));
		tasks.save(newTask("B", Position.of("4096")));
		tasks.save(newTask("C", Position.of("2048")));
		entityManager.flush();

		assertThat(tasks.findLastPosition(projectId, TaskStatus.TODO)).contains(Position.of("4096"));
		assertThat(tasks.findLastPosition(projectId, TaskStatus.DONE)).isEmpty();
	}

	@Test
	void databaseRejectsDuplicateTaskNumbers() {
		tasks.save(Task.create(projectId, 7, "A", null, TaskPriority.LOW, null, Position.first(), reporter, NOW));
		entityManager.flush();

		tasks.save(Task.create(projectId, 7, "B", null, TaskPriority.LOW, null, Position.first(), reporter, NOW));
		assertThatThrownBy(entityManager::flush).isInstanceOf(PersistenceException.class);
	}

	@Test
	void persistsCommentsAndDeletesThemWithTheirTask() {
		Task task = tasks.save(newTask("Con comentarios", Position.first()));
		Comment comment = comments.save(Comment.post(task.id(), reporter, "Primer comentario", NOW));
		entityManager.flush();
		entityManager.clear();

		assertThat(comments.findById(comment.id())).get()
			.extracting(Comment::content)
			.isEqualTo("Primer comentario");

		tasks.delete(tasks.findById(task.id()).orElseThrow());
		entityManager.flush();
		entityManager.clear();
		assertThat(comments.findById(comment.id())).isEmpty();
	}

	/**
	 * Un agregado nuevo se inserta con {@code persist} y {@code save} devuelve la misma instancia.
	 * Con {@code merge} devolvería una copia sin los eventos de dominio pendientes.
	 */
	@Test
	void newAggregatesArePersistedNotMerged() {
		User user = User.register("Luis", new Email("luis@example.com"), "hash", NOW);
		Project project = Project.create(new ProjectKey("NEW"), "Nuevo", null, reporter, NOW);
		Task task = newTask("Nueva", Position.first());
		Comment comment = Comment.post(task.id(), reporter, "Hola", NOW);

		assertThat(users.save(user)).isSameAs(user);
		assertThat(projects.save(project)).isSameAs(project);
		assertThat(tasks.save(task)).isSameAs(task);
		assertThat(comments.save(comment)).isSameAs(comment);
		assertThat(user.peekDomainEvents()).hasSize(1);
		assertThat(project.peekDomainEvents()).hasSize(1);
	}

}

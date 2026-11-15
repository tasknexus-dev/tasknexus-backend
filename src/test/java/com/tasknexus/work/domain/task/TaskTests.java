package com.tasknexus.work.domain.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.domain.ConcurrencyConflictException;
import com.tasknexus.work.TaskKey;
import com.tasknexus.work.TaskPriority;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.events.TaskAssigned;
import com.tasknexus.work.events.TaskCompleted;
import com.tasknexus.work.events.TaskCreated;
import com.tasknexus.work.events.TaskDeleted;
import com.tasknexus.work.events.TaskMoved;
import com.tasknexus.work.events.TaskReopened;

class TaskTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	private static final Instant LATER = NOW.plusSeconds(3600);

	private final ProjectId projectId = ProjectId.newId();

	private final UserId reporter = UserId.newId();

	private final UserId ana = UserId.newId();

	private Task task;

	@BeforeEach
	void createTask() {
		task = Task.create(projectId, 42, "  Diseñar login ", null, TaskPriority.HIGH, LocalDate.of(2026, 11, 20),
				Position.first(), reporter, NOW);
	}

	@Test
	void createStartsInTodoAndEmitsEvent() {
		assertThat(task.status()).isEqualTo(TaskStatus.TODO);
		assertThat(task.title()).isEqualTo("Diseñar login");
		assertThat(task.completedAt()).isEmpty();
		assertThat(task.assigneeId()).isEmpty();
		assertThat(task.keyIn("TN")).hasToString("TN-42");
		assertThat(task.peekDomainEvents()).singleElement()
			.isEqualTo(new TaskCreated(task.id(), projectId, 42, "Diseñar login", reporter, NOW));
	}

	@Test
	void titleIsRequiredAndLimited() {
		assertThatThrownBy(() -> task.rename(" ", NOW)).extracting("code").isEqualTo("task.title.invalid");
		assertThatThrownBy(() -> task.rename("x".repeat(Task.TITLE_MAX + 1), NOW)).extracting("code")
			.isEqualTo("task.title.invalid");
	}

	@Test
	void movingToDoneCompletesTheTask() {
		task.pullDomainEvents();

		task.moveTo(TaskStatus.DONE, Position.first(), ana, LATER);

		assertThat(task.status()).isEqualTo(TaskStatus.DONE);
		assertThat(task.completedAt()).contains(LATER);
		assertThat(task.peekDomainEvents()).containsExactly(
				new TaskMoved(task.id(), projectId, TaskStatus.TODO, TaskStatus.DONE, ana, LATER),
				new TaskCompleted(task.id(), projectId, ana, LATER));
	}

	@Test
	void movingOutOfDoneReopensTheTask() {
		task.moveTo(TaskStatus.DONE, Position.first(), ana, NOW);
		task.pullDomainEvents();

		task.moveTo(TaskStatus.IN_REVIEW, Position.first(), ana, LATER);

		assertThat(task.completedAt()).isEmpty();
		assertThat(task.peekDomainEvents()).containsExactly(
				new TaskMoved(task.id(), projectId, TaskStatus.DONE, TaskStatus.IN_REVIEW, ana, LATER),
				new TaskReopened(task.id(), projectId, ana, LATER));
	}

	@Test
	void reorderingWithinColumnChangesPositionWithoutEvents() {
		task.pullDomainEvents();

		task.moveTo(TaskStatus.TODO, Position.of("5000"), ana, LATER);

		assertThat(task.position()).isEqualTo(Position.of("5000"));
		assertThat(task.peekDomainEvents()).isEmpty();
	}

	@Test
	void movingToSameStatusAndPositionIsNoOp() {
		task.pullDomainEvents();
		task.moveTo(TaskStatus.TODO, Position.first(), ana, LATER);
		assertThat(task.updatedAt()).isEqualTo(NOW);
		assertThat(task.peekDomainEvents()).isEmpty();
	}

	@Test
	void assignEmitsEventOnlyWhenAssigneeChanges() {
		task.pullDomainEvents();

		task.assignTo(ana, reporter, LATER);
		task.assignTo(ana, reporter, LATER);
		task.assignTo(null, reporter, LATER);

		assertThat(task.assigneeId()).isEmpty();
		assertThat(task.peekDomainEvents()).containsExactly(
				new TaskAssigned(task.id(), projectId, null, ana, reporter, LATER),
				new TaskAssigned(task.id(), projectId, ana, null, reporter, LATER));
	}

	@Test
	void markDeletedRecordsWhoDeletedIt() {
		task.pullDomainEvents();

		task.markDeleted(ana, LATER);

		assertThat(task.peekDomainEvents()).singleElement()
			.isEqualTo(new TaskDeleted(task.id(), projectId, 42, "Diseñar login", ana, LATER));
	}

	@Test
	void staleVersionIsRejected() {
		task.ensureVersion(0);
		assertThatThrownBy(() -> task.ensureVersion(3)).isInstanceOf(ConcurrencyConflictException.class)
			.extracting("code")
			.isEqualTo("concurrency.conflict");
	}

	@Test
	void overdueOnlyWhenPastDueAndNotDone() {
		LocalDate dayAfterDue = LocalDate.of(2026, 11, 21);
		assertThat(task.isOverdue(LocalDate.of(2026, 11, 20))).isFalse();
		assertThat(task.isOverdue(dayAfterDue)).isTrue();

		task.moveTo(TaskStatus.DONE, Position.first(), ana, LATER);
		assertThat(task.isOverdue(dayAfterDue)).isFalse();
	}

	@Test
	void taskKeyParsesAndFormats() {
		TaskKey key = TaskKey.parse(" tn-7 ");
		assertThat(key.projectKey()).isEqualTo("TN");
		assertThat(key.number()).isEqualTo(7);
		assertThatThrownBy(() -> TaskKey.parse("TN-0")).extracting("code").isEqualTo("task.key.invalid");
	}

}

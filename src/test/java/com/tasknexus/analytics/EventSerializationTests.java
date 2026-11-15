package com.tasknexus.analytics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.events.core.EventSerializer;

import com.tasknexus.TestcontainersConfiguration;
import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.ProjectRole;
import com.tasknexus.projects.events.MemberAdded;
import com.tasknexus.projects.events.MemberRoleChanged;
import com.tasknexus.projects.events.ProjectCreated;
import com.tasknexus.shared.domain.DomainEvent;
import com.tasknexus.work.CommentId;
import com.tasknexus.work.TaskId;
import com.tasknexus.work.TaskStatus;
import com.tasknexus.work.events.CommentAdded;
import com.tasknexus.work.events.TaskAssigned;
import com.tasknexus.work.events.TaskDeleted;
import com.tasknexus.work.events.TaskMoved;

/**
 * Los eventos con listeners se guardan serializados en {@code event_publication} y, si quedan
 * pendientes, se deserializan al arrancar. Esta prueba asegura que el viaje de ida y vuelta conserva
 * el evento (IDs tipados, enums y valores nulos incluidos).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class EventSerializationTests {

	private static final Instant NOW = Instant.parse("2026-11-15T10:00:00Z");

	@Autowired
	private EventSerializer serializer;

	static List<DomainEvent> events() {
		ProjectId project = ProjectId.newId();
		UserId actor = UserId.newId();
		TaskId task = TaskId.newId();
		return List.of(new ProjectCreated(project, "TN", "TaskNexus", actor, NOW),
				new MemberAdded(project, UserId.newId(), ProjectRole.MEMBER, actor, NOW),
				new MemberRoleChanged(project, UserId.newId(), ProjectRole.VIEWER, ProjectRole.ADMIN, actor, NOW),
				new TaskMoved(task, project, TaskStatus.TODO, TaskStatus.DONE, actor, NOW),
				new TaskAssigned(task, project, actor, null, actor, NOW),
				new TaskDeleted(task, project, 7, "Borrada", actor, NOW),
				new CommentAdded(CommentId.newId(), task, actor, NOW));
	}

	@ParameterizedTest
	@MethodSource("events")
	void survivesTheRoundTrip(DomainEvent event) {
		Object serialized = serializer.serialize(event);

		assertThat(serializer.deserialize(serialized, event.getClass())).isEqualTo(event);
	}

}

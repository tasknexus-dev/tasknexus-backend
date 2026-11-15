package com.tasknexus.analytics.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.tasknexus.analytics.application.ActivityLog;
import com.tasknexus.analytics.domain.ActivityAction;
import com.tasknexus.analytics.domain.ActivityEntry;
import com.tasknexus.analytics.domain.ActivityEntry.TaskSnapshot;
import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.shared.application.PageResult;
import com.tasknexus.work.TaskId;

/**
 * Adaptador JDBC del historial. Es una tabla de solo inserción, así que no necesita JPA; los datos
 * variables de cada entrada van en la columna {@code details} (JSONB).
 */
@Repository
class JdbcActivityLog implements ActivityLog {

	// Los CAST fijan el tipo de los parámetros nulos. El EXISTS evita violar la FK si el proyecto se
	// borró antes de que el listener (asíncrono) procesara el evento.
	private static final String INSERT = """
			INSERT INTO activity_log (id, project_id, task_id, actor_id, action, details, occurred_at)
			SELECT :id, :projectId, CAST(:taskId AS uuid), :actorId, :action,
			       jsonb_strip_nulls(jsonb_build_object(
			           'taskNumber', CAST(:taskNumber AS integer),
			           'taskTitle', CAST(:taskTitle AS text),
			           'subjectId', CAST(:subjectId AS uuid),
			           'from', CAST(:from AS text),
			           'to', CAST(:to AS text))),
			       :occurredAt
			WHERE EXISTS (SELECT 1 FROM projects WHERE id = :projectId)
			""";

	private static final String SELECT = """
			SELECT id, project_id, task_id, actor_id, action, occurred_at,
			       CAST(details ->> 'taskNumber' AS integer) AS task_number,
			       details ->> 'taskTitle' AS task_title,
			       CAST(details ->> 'subjectId' AS uuid) AS subject_id,
			       details ->> 'from' AS from_value,
			       details ->> 'to' AS to_value
			FROM activity_log
			WHERE project_id = :projectId AND (CAST(:taskId AS uuid) IS NULL OR task_id = CAST(:taskId AS uuid))
			ORDER BY occurred_at DESC, id DESC
			LIMIT :limit OFFSET :offset
			""";

	private static final String COUNT = """
			SELECT count(*) FROM activity_log
			WHERE project_id = :projectId AND (CAST(:taskId AS uuid) IS NULL OR task_id = CAST(:taskId AS uuid))
			""";

	private final JdbcClient jdbc;

	JdbcActivityLog(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void append(ActivityEntry entry) {
		TaskSnapshot task = entry.task();
		jdbc.sql(INSERT)
			.param("id", entry.id())
			.param("projectId", entry.projectId().value())
			.param("taskId", task == null ? null : task.id().value())
			.param("actorId", entry.actor().value())
			.param("action", entry.action().name())
			.param("taskNumber", task == null ? null : task.number())
			.param("taskTitle", task == null ? null : task.title())
			.param("subjectId", entry.subject() == null ? null : entry.subject().value())
			.param("from", entry.from())
			.param("to", entry.to())
			.param("occurredAt", OffsetDateTime.ofInstant(entry.occurredAt(), ZoneOffset.UTC))
			.update();
	}

	@Override
	public PageResult<ActivityEntry> page(ProjectId projectId, Optional<TaskId> task, int page, int size) {
		UUID taskId = task.map(TaskId::value).orElse(null);
		long total = jdbc.sql(COUNT)
			.param("projectId", projectId.value())
			.param("taskId", taskId)
			.query(Long.class)
			.single();
		List<ActivityEntry> items = jdbc.sql(SELECT)
			.param("projectId", projectId.value())
			.param("taskId", taskId)
			.param("limit", size)
			.param("offset", (long) page * size)
			.query((rs, row) -> map(rs))
			.list();
		return new PageResult<>(items, page, size, total);
	}

	private static ActivityEntry map(ResultSet rs) throws SQLException {
		UUID taskId = rs.getObject("task_id", UUID.class);
		UUID subjectId = rs.getObject("subject_id", UUID.class);
		TaskSnapshot task = taskId == null ? null
				: new TaskSnapshot(new TaskId(taskId), rs.getObject("task_number", Integer.class),
						rs.getString("task_title"));
		return new ActivityEntry(rs.getObject("id", UUID.class), new ProjectId(rs.getObject("project_id", UUID.class)),
				ActivityAction.valueOf(rs.getString("action")), new UserId(rs.getObject("actor_id", UUID.class)), task,
				subjectId == null ? null : new UserId(subjectId), rs.getString("from_value"), rs.getString("to_value"),
				rs.getObject("occurred_at", OffsetDateTime.class).toInstant());
	}

}

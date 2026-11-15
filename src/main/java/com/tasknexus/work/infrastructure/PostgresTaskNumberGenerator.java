package com.tasknexus.work.infrastructure;

import java.sql.PreparedStatement;
import java.sql.ResultSet;

import jakarta.persistence.EntityManager;

import org.hibernate.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.projects.ProjectId;
import com.tasknexus.work.domain.task.TaskNumberGenerator;

/**
 * Asigna números de tarea con un único {@code INSERT … ON CONFLICT DO UPDATE … RETURNING}:
 * PostgreSQL bloquea la fila del proyecto, así que dos creaciones simultáneas nunca reciben el mismo número.
 * Se ejecuta dentro de la transacción que crea la tarea; si esta falla, el número tampoco se consume.
 */
@Component
class PostgresTaskNumberGenerator implements TaskNumberGenerator {

	private static final String NEXT_NUMBER_SQL = """
			INSERT INTO task_number_sequences (project_id, last_number) VALUES (?, 1)
			ON CONFLICT (project_id) DO UPDATE SET last_number = task_number_sequences.last_number + 1
			RETURNING last_number
			""";

	private final EntityManager entityManager;

	PostgresTaskNumberGenerator(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public int nextNumber(ProjectId projectId) {
		return entityManager.unwrap(Session.class).doReturningWork(connection -> {
			try (PreparedStatement statement = connection.prepareStatement(NEXT_NUMBER_SQL)) {
				statement.setObject(1, projectId.value());
				try (ResultSet result = statement.executeQuery()) {
					result.next();
					return result.getInt(1);
				}
			}
		});
	}

}

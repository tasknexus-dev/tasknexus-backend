package com.tasknexus.projects.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.tasknexus.RepositoryTest;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.domain.Email;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.ProjectRole;
import com.tasknexus.projects.domain.Project;
import com.tasknexus.projects.domain.ProjectKey;
import com.tasknexus.projects.domain.ProjectRepository;

/**
 * Bloqueo optimista del agregado Project con transacciones reales (confirmadas), porque la versión
 * forzada por {@code findByIdForUpdate} se incrementa al confirmar. Limpia sus datos al terminar.
 */
@RepositoryTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ProjectConcurrencyTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	@Autowired
	private ProjectRepository projects;

	@Autowired
	private UserRepository users;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private PlatformTransactionManager transactionManager;

	private TransactionTemplate tx;

	private TransactionTemplate newTx;

	private UserId owner;

	private UserId ana;

	private UserId luis;

	private ProjectId projectId;

	@BeforeEach
	void createCommittedData() {
		tx = new TransactionTemplate(transactionManager);
		newTx = new TransactionTemplate(transactionManager);
		newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		tx.executeWithoutResult(status -> {
			owner = users.save(User.register("Owner", new Email("lock-owner@example.com"), "hash", NOW)).id();
			ana = users.save(User.register("Ana", new Email("lock-ana@example.com"), "hash", NOW)).id();
			luis = users.save(User.register("Luis", new Email("lock-luis@example.com"), "hash", NOW)).id();
			projectId = projects.save(Project.create(new ProjectKey("LOCK"), "Lock", null, owner, NOW)).id();
		});
	}

	@AfterEach
	void deleteCommittedData() {
		tx.executeWithoutResult(status -> {
			entityManager.createNativeQuery("DELETE FROM projects WHERE id = :id")
				.setParameter("id", projectId.value())
				.executeUpdate();
			entityManager.createNativeQuery("DELETE FROM users WHERE email LIKE 'lock-%@example.com'").executeUpdate();
		});
	}

	private long currentVersion() {
		return tx.execute(status -> projects.findById(projectId).orElseThrow().version());
	}

	@Test
	void membershipChangeIncrementsAggregateVersion() {
		long before = currentVersion();

		// Solo cambia project_members; la fila de projects no, pero la versión del agregado debe subir.
		tx.executeWithoutResult(status -> projects.findByIdForUpdate(projectId)
			.orElseThrow()
			.addMember(ana, ProjectRole.MEMBER, owner, NOW));

		assertThat(currentVersion()).isEqualTo(before + 1);
	}

	@Test
	void concurrentChangesToTheSameProjectAreDetected() {
		assertThatThrownBy(() -> tx.executeWithoutResult(statusA -> {
			// Administrador A carga el proyecto…
			Project seenByA = projects.findByIdForUpdate(projectId).orElseThrow();

			// …mientras tanto B añade a Luis y confirma.
			newTx.executeWithoutResult(statusB -> projects.findByIdForUpdate(projectId)
				.orElseThrow()
				.addMember(luis, ProjectRole.MEMBER, owner, NOW));

			// A trabaja con una versión obsoleta: su confirmación debe fallar.
			seenByA.addMember(ana, ProjectRole.ADMIN, owner, NOW);
		})).isInstanceOf(ObjectOptimisticLockingFailureException.class);

		Project result = tx.execute(status -> {
			Project project = projects.findById(projectId).orElseThrow();
			project.memberships().size(); // inicializa la colección dentro de la transacción
			return project;
		});
		assertThat(result.isMember(luis)).isTrue();
		assertThat(result.isMember(ana)).isFalse();
	}

}

package com.tasknexus.projects.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.tasknexus.RepositoryTest;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.domain.Email;
import com.tasknexus.identity.domain.User;
import com.tasknexus.identity.domain.UserRepository;
import com.tasknexus.projects.ProjectRole;
import com.tasknexus.projects.domain.Project;
import com.tasknexus.projects.domain.ProjectKey;
import com.tasknexus.projects.domain.ProjectRepository;

@RepositoryTest
class ProjectRepositoryTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	@Autowired
	private ProjectRepository projects;

	@Autowired
	private UserRepository users;

	@Autowired
	private EntityManager entityManager;

	private UserId owner;

	private UserId ana;

	@BeforeEach
	void createUsers() {
		owner = users.save(User.register("Owner", new Email("owner@example.com"), "hash", NOW)).id();
		ana = users.save(User.register("Ana", new Email("ana@example.com"), "hash", NOW)).id();
	}

	private Project reload(Project project) {
		entityManager.flush();
		entityManager.clear();
		return projects.findById(project.id()).orElseThrow();
	}

	private Project reloadForUpdate(Project project) {
		entityManager.flush();
		entityManager.clear();
		return projects.findByIdForUpdate(project.id()).orElseThrow();
	}

	@Test
	void persistsProjectWithOwnerMembership() {
		Project project = projects.save(Project.create(new ProjectKey("TN"), "TaskNexus", null, owner, NOW));

		Project found = reload(project);

		assertThat(found.key().value()).isEqualTo("TN");
		assertThat(found.ownerId()).isEqualTo(owner);
		assertThat(found.roleOf(owner)).contains(ProjectRole.OWNER);
		assertThat(found.memberships()).hasSize(1);
		assertThat(projects.existsByKey(new ProjectKey("tn"))).isTrue();
		assertThat(projects.existsByKey(new ProjectKey("XX"))).isFalse();
	}

	@Test
	void persistsMembershipChanges() {
		Project project = reloadForUpdate(projects.save(Project.create(new ProjectKey("TN"), "TaskNexus", null, owner, NOW)));

		project.addMember(ana, ProjectRole.MEMBER, owner, NOW);
		projects.save(project);
		project = reloadForUpdate(project);
		assertThat(project.roleOf(ana)).contains(ProjectRole.MEMBER);

		project.transferOwnership(ana, owner, NOW);
		projects.save(project);
		project = reloadForUpdate(project);
		assertThat(project.ownerId()).isEqualTo(ana);
		assertThat(project.roleOf(ana)).contains(ProjectRole.OWNER);
		assertThat(project.roleOf(owner)).contains(ProjectRole.ADMIN);

		project.removeMember(owner, ana, NOW);
		projects.save(project);
		project = reload(project);
		assertThat(project.isMember(owner)).isFalse();
		assertThat(project.memberships()).hasSize(1);
	}

}

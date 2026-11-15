package com.tasknexus.projects.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectRole;
import com.tasknexus.projects.events.MemberAdded;
import com.tasknexus.projects.events.MemberRemoved;
import com.tasknexus.projects.events.MemberRoleChanged;
import com.tasknexus.projects.events.OwnershipTransferred;
import com.tasknexus.projects.events.ProjectArchived;
import com.tasknexus.projects.events.ProjectCreated;
import com.tasknexus.shared.domain.DomainException;

class ProjectTests {

	private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

	private final UserId owner = UserId.newId();

	private final UserId ana = UserId.newId();

	private final UserId luis = UserId.newId();

	private Project project;

	@BeforeEach
	void createProject() {
		project = Project.create(new ProjectKey("tn"), "TaskNexus", "Gestor de tareas", owner, NOW);
	}

	private long ownersCount() {
		return project.memberships().stream().filter(m -> m.role() == ProjectRole.OWNER).count();
	}

	@Test
	void createRegistersCreatorAsSoleOwner() {
		assertThat(project.key().value()).isEqualTo("TN");
		assertThat(project.ownerId()).isEqualTo(owner);
		assertThat(project.roleOf(owner)).contains(ProjectRole.OWNER);
		assertThat(ownersCount()).isEqualTo(1);
		assertThat(project.peekDomainEvents()).singleElement()
			.isEqualTo(new ProjectCreated(project.id(), "TN", "TaskNexus", owner, NOW));
	}

	@Test
	void projectKeyMustFollowFormat() {
		for (String invalid : new String[] { "T", "1TN", "TN-1", "TASKNEXUS01", "" }) {
			assertThatThrownBy(() -> new ProjectKey(invalid)).extracting("code").isEqualTo("project.key.invalid");
		}
		assertThat(new ProjectKey(" web2 ").value()).isEqualTo("WEB2");
	}

	@Test
	void nameIsRequiredAndDescriptionOptional() {
		assertThatThrownBy(() -> Project.create(new ProjectKey("AB"), "  ", null, owner, NOW)).extracting("code")
			.isEqualTo("project.name.invalid");
		Project withoutDescription = Project.create(new ProjectKey("AB"), "Web", "   ", owner, NOW);
		assertThat(withoutDescription.description()).isEmpty();
	}

	@Nested
	class Members {

		@BeforeEach
		void clearEvents() {
			project.pullDomainEvents();
		}

		@Test
		void addMemberWithRole() {
			project.addMember(ana, ProjectRole.MEMBER, owner, NOW);

			assertThat(project.roleOf(ana)).contains(ProjectRole.MEMBER);
			assertThat(project.peekDomainEvents()).singleElement()
				.isEqualTo(new MemberAdded(project.id(), ana, ProjectRole.MEMBER, owner, NOW));
		}

		@Test
		void cannotAddSameUserTwice() {
			project.addMember(ana, ProjectRole.MEMBER, owner, NOW);
			assertThatThrownBy(() -> project.addMember(ana, ProjectRole.ADMIN, owner, NOW)).extracting("code")
				.isEqualTo("project.member.duplicate");
		}

		@Test
		void ownerRoleCannotBeGrantedDirectly() {
			assertThatThrownBy(() -> project.addMember(ana, ProjectRole.OWNER, owner, NOW)).extracting("code")
				.isEqualTo("project.owner.role-reserved");
			project.addMember(ana, ProjectRole.MEMBER, owner, NOW);
			assertThatThrownBy(() -> project.changeMemberRole(ana, ProjectRole.OWNER, owner, NOW))
				.extracting("code")
				.isEqualTo("project.owner.role-reserved");
		}

		@Test
		void changeRoleEmitsEventOnlyWhenRoleChanges() {
			project.addMember(ana, ProjectRole.MEMBER, owner, NOW);
			project.pullDomainEvents();

			project.changeMemberRole(ana, ProjectRole.MEMBER, owner, NOW);
			assertThat(project.peekDomainEvents()).isEmpty();

			project.changeMemberRole(ana, ProjectRole.VIEWER, owner, NOW);
			assertThat(project.roleOf(ana)).contains(ProjectRole.VIEWER);
			assertThat(project.peekDomainEvents()).singleElement()
				.isEqualTo(new MemberRoleChanged(project.id(), ana, ProjectRole.MEMBER, ProjectRole.VIEWER, owner, NOW));
		}

		@Test
		void ownerRoleIsLockedAndOwnerCannotBeRemoved() {
			assertThatThrownBy(() -> project.changeMemberRole(owner, ProjectRole.ADMIN, owner, NOW))
				.extracting("code")
				.isEqualTo("project.owner.role-locked");
			assertThatThrownBy(() -> project.removeMember(owner, owner, NOW)).extracting("code")
				.isEqualTo("project.owner.cannot-be-removed");
		}

		@Test
		void removeMember() {
			project.addMember(ana, ProjectRole.MEMBER, owner, NOW);
			project.pullDomainEvents();

			project.removeMember(ana, owner, NOW);

			assertThat(project.isMember(ana)).isFalse();
			assertThat(project.peekDomainEvents()).singleElement()
				.isEqualTo(new MemberRemoved(project.id(), ana, owner, NOW));
		}

		@Test
		void operationsOnNonMembersFail() {
			assertThatThrownBy(() -> project.removeMember(luis, owner, NOW)).extracting("code")
				.isEqualTo("project.member.not-found");
			assertThatThrownBy(() -> project.changeMemberRole(luis, ProjectRole.ADMIN, owner, NOW))
				.extracting("code")
				.isEqualTo("project.member.not-found");
		}

	}

	@Nested
	class Ownership {

		@Test
		void transferMakesNewOwnerAndDemotesPreviousToAdmin() {
			project.addMember(ana, ProjectRole.MEMBER, owner, NOW);
			project.pullDomainEvents();

			project.transferOwnership(ana, owner, NOW);

			assertThat(project.ownerId()).isEqualTo(ana);
			assertThat(project.roleOf(ana)).contains(ProjectRole.OWNER);
			assertThat(project.roleOf(owner)).contains(ProjectRole.ADMIN);
			assertThat(ownersCount()).isEqualTo(1);
			assertThat(project.peekDomainEvents()).singleElement()
				.isEqualTo(new OwnershipTransferred(project.id(), owner, ana, owner, NOW));
		}

		@Test
		void newOwnerMustAlreadyBeMember() {
			assertThatThrownBy(() -> project.transferOwnership(luis, owner, NOW)).extracting("code")
				.isEqualTo("project.member.not-found");
			assertThat(project.ownerId()).isEqualTo(owner);
		}

	}

	@Nested
	class Archiving {

		@Test
		void archivedProjectRejectsChangesUntilRestored() {
			project.pullDomainEvents();
			project.archive(owner, NOW);
			project.archive(owner, NOW);

			assertThat(project.isArchived()).isTrue();
			assertThat(project.peekDomainEvents()).singleElement()
				.isEqualTo(new ProjectArchived(project.id(), owner, NOW));
			assertThatThrownBy(() -> project.addMember(ana, ProjectRole.MEMBER, owner, NOW))
				.isInstanceOf(DomainException.class)
				.extracting("code")
				.isEqualTo("project.archived");
			assertThatThrownBy(() -> project.updateDetails("Otro", null, NOW)).extracting("code")
				.isEqualTo("project.archived");

			project.restore(owner, NOW);
			project.addMember(ana, ProjectRole.MEMBER, owner, NOW);
			assertThat(project.isMember(ana)).isTrue();
		}

	}

	@Test
	void permissionMatrix() {
		assertThat(ProjectRole.OWNER.canManageProject()).isTrue();
		assertThat(ProjectRole.ADMIN.canManageProject()).isFalse();

		assertThat(ProjectRole.ADMIN.canManageMembers()).isTrue();
		assertThat(ProjectRole.MEMBER.canManageMembers()).isFalse();

		assertThat(ProjectRole.MEMBER.canEditTasks()).isTrue();
		assertThat(ProjectRole.VIEWER.canEditTasks()).isFalse();

		assertThat(ProjectRole.VIEWER.canViewProject()).isTrue();
	}

}

package com.tasknexus.projects.application;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.UserDirectory;
import com.tasknexus.identity.UserId;
import com.tasknexus.identity.UserSummary;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.domain.Membership;
import com.tasknexus.projects.domain.Project;
import com.tasknexus.projects.domain.ProjectRepository;

/** Consultas de proyectos. Todas exigen que quien pregunta sea miembro (si no, 404). */
@Service
@Transactional(readOnly = true)
public class ProjectQueries {

	private static final Comparator<MemberView> MEMBER_ORDER = Comparator
		.comparing((MemberView member) -> member.role().ordinal())
		.thenComparing(member -> member.user().name() == null ? "" : member.user().name().toLowerCase(Locale.ROOT));

	private final ProjectRepository projects;

	private final ProjectReadModel readModel;

	private final UserDirectory users;

	ProjectQueries(ProjectRepository projects, ProjectReadModel readModel, UserDirectory users) {
		this.projects = projects;
		this.readModel = readModel;
		this.users = users;
	}

	public List<ProjectSummary> myProjects(UserId viewer, boolean archived) {
		return readModel.summariesFor(viewer, archived);
	}

	public ProjectDetails details(UserId viewer, ProjectId id) {
		Project project = load(id, viewer);
		UserSummary owner = users.findAll(List.of(project.ownerId()))
			.getOrDefault(project.ownerId(), unknown(project.ownerId()));
		return new ProjectDetails(project.id(), project.key().value(), project.name(),
				project.description().orElse(null), project.isArchived(), owner, project.roleOf(viewer).orElseThrow(),
				project.memberships().size(), project.createdAt(), project.updatedAt(), project.version());
	}

	/** Ordenados por rol (OWNER primero) y después por nombre. */
	public List<MemberView> members(UserId viewer, ProjectId id) {
		List<Membership> memberships = load(id, viewer).memberships();
		Map<UserId, UserSummary> summaries = users.findAll(memberships.stream().map(Membership::userId).toList());
		return memberships.stream()
			.map(m -> new MemberView(summaries.getOrDefault(m.userId(), unknown(m.userId())), m.role(), m.joinedAt()))
			.sorted(MEMBER_ORDER)
			.toList();
	}

	public MemberView member(UserId viewer, ProjectId id, UserId member) {
		return members(viewer, id).stream()
			.filter(view -> view.user().id().equals(member))
			.findFirst()
			.orElseThrow(ProjectService::projectNotFound);
	}

	private Project load(ProjectId id, UserId viewer) {
		return projects.findById(id)
			.filter(project -> project.isMember(viewer))
			.orElseThrow(ProjectService::projectNotFound);
	}

	/** No debería ocurrir (hay FK a users), pero así un dato inesperado no rompe la pantalla. */
	private static UserSummary unknown(UserId id) {
		return new UserSummary(id, "Usuario desconocido", null, null);
	}

}

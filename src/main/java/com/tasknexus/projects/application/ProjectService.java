package com.tasknexus.projects.application;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.UserDirectory;
import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.ProjectRole;
import com.tasknexus.projects.domain.Project;
import com.tasknexus.projects.domain.ProjectKey;
import com.tasknexus.projects.domain.ProjectRepository;
import com.tasknexus.shared.application.DomainEventPublisher;
import com.tasknexus.shared.domain.ConcurrencyConflictException;
import com.tasknexus.shared.domain.ConflictException;
import com.tasknexus.shared.domain.ForbiddenException;
import com.tasknexus.shared.domain.NotFoundException;

/**
 * Casos de uso que modifican proyectos y miembros. Cada método: carga el agregado, comprueba los
 * permisos del actor ({@link ProjectRole}), invoca el método de negocio, guarda y publica eventos.
 * <p>
 * Quien no es miembro recibe 404 (no se revela que el proyecto existe); un miembro sin permiso, 403.
 */
@Service
public class ProjectService {

	private final ProjectRepository projects;

	private final UserDirectory users;

	private final DomainEventPublisher events;

	private final Clock clock;

	ProjectService(ProjectRepository projects, UserDirectory users, DomainEventPublisher events, Clock clock) {
		this.projects = projects;
		this.users = users;
		this.events = events;
		this.clock = clock;
	}

	/** CreateProject: el creador queda como propietario. */
	@Transactional
	public ProjectId create(UserId actor, String key, String name, String description) {
		ProjectKey projectKey = new ProjectKey(key);
		if (projects.existsByKey(projectKey)) {
			throw new ConflictException("project.key.taken", "Ya existe un proyecto con la clave " + projectKey);
		}
		Project project = Project.create(projectKey, name, description, actor, clock.instant());
		return saveAndPublish(project).id();
	}

	/** UpdateProject: {@code expectedVersion} evita pisar los cambios que otra persona guardó antes. */
	@Transactional
	public void update(UserId actor, ProjectId id, String name, String description, long expectedVersion) {
		Project project = loadForUpdate(id, actor);
		require(roleOf(project, actor).canManageProject());
		if (project.version() != expectedVersion) {
			throw new ConcurrencyConflictException("El proyecto", expectedVersion, project.version());
		}
		project.updateDetails(name, description, clock.instant());
		saveAndPublish(project);
	}

	/** ArchiveProject: queda en solo lectura. */
	@Transactional
	public void archive(UserId actor, ProjectId id) {
		Project project = loadForUpdate(id, actor);
		require(roleOf(project, actor).canManageProject());
		project.archive(actor, clock.instant());
		saveAndPublish(project);
	}

	@Transactional
	public void restore(UserId actor, ProjectId id) {
		Project project = loadForUpdate(id, actor);
		require(roleOf(project, actor).canManageProject());
		project.restore(actor, clock.instant());
		saveAndPublish(project);
	}

	/** DeleteProject: borra también sus miembros, tareas y comentarios (ON DELETE CASCADE). */
	@Transactional
	public void delete(UserId actor, ProjectId id) {
		Project project = loadForUpdate(id, actor);
		require(roleOf(project, actor).canManageProject());
		projects.delete(project);
	}

	/** AddMember: el usuario debe existir y estar activo; nadie puede añadir a otro como OWNER. */
	@Transactional
	public void addMember(UserId actor, ProjectId id, UserId user, ProjectRole role) {
		Project project = loadForUpdate(id, actor);
		ProjectRole actorRole = roleOf(project, actor);
		require(actorRole.canManageMembers());
		requireCanAssign(actorRole, role);
		if (users.findActive(user).isEmpty()) {
			throw new NotFoundException("user.not-found", "El usuario no existe");
		}
		project.addMember(user, role, actor, clock.instant());
		saveAndPublish(project);
	}

	/** ChangeRole: el actor debe poder gestionar tanto el rol actual del miembro como el nuevo. */
	@Transactional
	public void changeMemberRole(UserId actor, ProjectId id, UserId member, ProjectRole newRole) {
		Project project = loadForUpdate(id, actor);
		ProjectRole actorRole = roleOf(project, actor);
		require(actorRole.canManageMembers());
		requireCanAssign(actorRole, currentRole(project, member));
		requireCanAssign(actorRole, newRole);
		project.changeMemberRole(member, newRole, actor, clock.instant());
		saveAndPublish(project);
	}

	/** RemoveMember: cualquiera puede salir de un proyecto (salvo el propietario); expulsar exige permiso. */
	@Transactional
	public void removeMember(UserId actor, ProjectId id, UserId member) {
		Project project = loadForUpdate(id, actor);
		ProjectRole actorRole = roleOf(project, actor);
		if (!member.equals(actor)) {
			require(actorRole.canManageMembers());
			requireCanAssign(actorRole, currentRole(project, member));
		}
		project.removeMember(member, actor, clock.instant());
		saveAndPublish(project);
	}

	/** TransferOwnership: solo el propietario; él pasa a ADMIN. */
	@Transactional
	public void transferOwnership(UserId actor, ProjectId id, UserId newOwner) {
		Project project = loadForUpdate(id, actor);
		require(roleOf(project, actor).canManageProject());
		project.transferOwnership(newOwner, actor, clock.instant());
		saveAndPublish(project);
	}

	private Project loadForUpdate(ProjectId id, UserId actor) {
		return projects.findByIdForUpdate(id)
			.filter(project -> project.isMember(actor))
			.orElseThrow(ProjectService::projectNotFound);
	}

	private Project saveAndPublish(Project project) {
		Project saved = projects.save(project);
		events.publishFrom(saved);
		return saved;
	}

	static NotFoundException projectNotFound() {
		return new NotFoundException("project.not-found", "El proyecto no existe");
	}

	private static ProjectRole roleOf(Project project, UserId user) {
		return project.roleOf(user).orElseThrow(ProjectService::projectNotFound);
	}

	/** El rol actual del miembro; si no lo es, deja que el dominio responda con su error. */
	private static ProjectRole currentRole(Project project, UserId member) {
		return project.roleOf(member).orElse(null);
	}

	/** OWNER nunca se asigna así: se deja pasar para que el dominio explique cómo hacerlo. */
	private static void requireCanAssign(ProjectRole actorRole, ProjectRole target) {
		if (target != null && target != ProjectRole.OWNER) {
			require(actorRole.canAssign(target));
		}
	}

	private static void require(boolean allowed) {
		if (!allowed) {
			throw new ForbiddenException("project.forbidden", "Tu rol en el proyecto no permite esta acción");
		}
	}

}

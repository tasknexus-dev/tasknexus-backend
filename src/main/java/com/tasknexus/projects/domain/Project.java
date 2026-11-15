package com.tasknexus.projects.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.ProjectRole;
import com.tasknexus.projects.events.MemberAdded;
import com.tasknexus.projects.events.MemberRemoved;
import com.tasknexus.projects.events.MemberRoleChanged;
import com.tasknexus.projects.events.OwnershipTransferred;
import com.tasknexus.projects.events.ProjectArchived;
import com.tasknexus.projects.events.ProjectCreated;
import com.tasknexus.projects.events.ProjectRestored;
import com.tasknexus.shared.domain.AggregateRoot;
import com.tasknexus.shared.domain.ConflictException;
import com.tasknexus.shared.domain.DomainException;
import com.tasknexus.shared.domain.NotFoundException;
import com.tasknexus.shared.domain.Validations;

/**
 * Agregado Project. Invariantes:
 * <ul>
 * <li>Siempre hay exactamente un miembro con rol {@code OWNER}, y coincide con {@code ownerId}.</li>
 * <li>El rol OWNER solo cambia de manos con {@link #transferOwnership}.</li>
 * <li>Un usuario no puede ser miembro dos veces.</li>
 * <li>Un proyecto archivado no admite cambios (salvo restaurarlo).</li>
 * </ul>
 * Quién puede ejecutar cada operación (permisos) lo comprueba la capa de aplicación con {@link #roleOf}.
 */
@Entity
@Table(name = "projects")
public class Project extends AggregateRoot {

	public static final int NAME_MAX = 100;

	public static final int DESCRIPTION_MAX = 2000;

	@Id
	private UUID id;

	@Column(name = "project_key", nullable = false, updatable = false, length = ProjectKey.MAX_LENGTH)
	private ProjectKey projectKey;

	@Column(nullable = false, length = NAME_MAX)
	private String name;

	@Column(length = DESCRIPTION_MAX)
	private String description;

	@Column(name = "owner_id", nullable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private boolean archived;

	@OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("joinedAt ASC")
	private List<Membership> memberships = new ArrayList<>();

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	// No se llama "version": Spring Data leería el método version() (0 si es nulo) y trataría
	// la entidad nueva como existente, haciendo merge en lugar de persist.
	@Version
	@Column(name = "version")
	private Long lockVersion;

	protected Project() {
		// requerido por JPA
	}

	public static Project create(ProjectKey key, String name, String description, UserId owner, Instant now) {
		Objects.requireNonNull(owner, "owner");
		Project project = new Project();
		project.id = ProjectId.newId().value();
		project.projectKey = Objects.requireNonNull(key, "key");
		project.name = validName(name);
		project.description = validDescription(description);
		project.ownerId = owner.value();
		project.archived = false;
		project.createdAt = Objects.requireNonNull(now, "now");
		project.updatedAt = now;
		project.memberships.add(new Membership(project, owner, ProjectRole.OWNER, now));
		project.registerEvent(new ProjectCreated(project.id(), key.value(), project.name, owner, now));
		return project;
	}

	public void updateDetails(String name, String description, Instant now) {
		ensureActive();
		this.name = validName(name);
		this.description = validDescription(description);
		this.updatedAt = now;
	}

	public void addMember(UserId user, ProjectRole role, UserId actor, Instant now) {
		Objects.requireNonNull(user, "user");
		Objects.requireNonNull(role, "role");
		ensureActive();
		if (role == ProjectRole.OWNER) {
			throw ownerRoleReserved();
		}
		if (isMember(user)) {
			throw new ConflictException("project.member.duplicate", "El usuario ya es miembro del proyecto");
		}
		memberships.add(new Membership(this, user, role, now));
		updatedAt = now;
		registerEvent(new MemberAdded(id(), user, role, actor, now));
	}

	public void changeMemberRole(UserId user, ProjectRole newRole, UserId actor, Instant now) {
		Objects.requireNonNull(newRole, "newRole");
		ensureActive();
		if (newRole == ProjectRole.OWNER) {
			throw ownerRoleReserved();
		}
		Membership membership = requireMembership(user);
		if (membership.role() == ProjectRole.OWNER) {
			throw new DomainException("project.owner.role-locked",
					"No se puede cambiar el rol del propietario; transfiere antes la propiedad");
		}
		ProjectRole previous = membership.role();
		if (previous == newRole) {
			return;
		}
		membership.changeRole(newRole);
		updatedAt = now;
		registerEvent(new MemberRoleChanged(id(), user, previous, newRole, actor, now));
	}

	public void removeMember(UserId user, UserId actor, Instant now) {
		ensureActive();
		Membership membership = requireMembership(user);
		if (membership.role() == ProjectRole.OWNER) {
			throw new DomainException("project.owner.cannot-be-removed",
					"No se puede expulsar al propietario; transfiere antes la propiedad");
		}
		memberships.remove(membership);
		updatedAt = now;
		registerEvent(new MemberRemoved(id(), user, actor, now));
	}

	/** El nuevo propietario debe ser ya miembro; el propietario anterior pasa a ADMIN. */
	public void transferOwnership(UserId newOwner, UserId actor, Instant now) {
		ensureActive();
		Membership target = requireMembership(newOwner);
		if (target.role() == ProjectRole.OWNER) {
			return;
		}
		Membership current = requireMembership(ownerId());
		current.changeRole(ProjectRole.ADMIN);
		target.changeRole(ProjectRole.OWNER);
		UserId previousOwner = ownerId();
		ownerId = newOwner.value();
		updatedAt = now;
		registerEvent(new OwnershipTransferred(id(), previousOwner, newOwner, actor, now));
	}

	public void archive(UserId actor, Instant now) {
		if (archived) {
			return;
		}
		archived = true;
		updatedAt = now;
		registerEvent(new ProjectArchived(id(), actor, now));
	}

	public void restore(UserId actor, Instant now) {
		if (!archived) {
			return;
		}
		archived = false;
		updatedAt = now;
		registerEvent(new ProjectRestored(id(), actor, now));
	}

	public Optional<ProjectRole> roleOf(UserId user) {
		return membershipOf(user).map(Membership::role);
	}

	public boolean isMember(UserId user) {
		return membershipOf(user).isPresent();
	}

	private Optional<Membership> membershipOf(UserId user) {
		Objects.requireNonNull(user, "user");
		return memberships.stream().filter(m -> m.belongsTo(user)).findFirst();
	}

	private Membership requireMembership(UserId user) {
		return membershipOf(user).orElseThrow(
				() -> new NotFoundException("project.member.not-found", "El usuario no es miembro del proyecto"));
	}

	private void ensureActive() {
		if (archived) {
			throw new DomainException("project.archived", "El proyecto está archivado y no admite cambios");
		}
	}

	private static DomainException ownerRoleReserved() {
		return new DomainException("project.owner.role-reserved",
				"El rol de propietario solo se asigna transfiriendo la propiedad");
	}

	private static String validName(String name) {
		return Validations.requireText(name, NAME_MAX, "project.name.invalid",
				"El nombre del proyecto es obligatorio y admite como máximo " + NAME_MAX + " caracteres");
	}

	private static String validDescription(String description) {
		return Validations.optionalText(description, DESCRIPTION_MAX, "project.description.invalid",
				"La descripción admite como máximo " + DESCRIPTION_MAX + " caracteres");
	}

	public ProjectId id() {
		return new ProjectId(id);
	}

	public ProjectKey key() {
		return projectKey;
	}

	public String name() {
		return name;
	}

	public Optional<String> description() {
		return Optional.ofNullable(description);
	}

	public UserId ownerId() {
		return new UserId(ownerId);
	}

	public boolean isArchived() {
		return archived;
	}

	public List<Membership> memberships() {
		return Collections.unmodifiableList(memberships);
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Instant updatedAt() {
		return updatedAt;
	}

	public long version() {
		return lockVersion == null ? 0 : lockVersion;
	}

	@Override
	public boolean equals(Object other) {
		return this == other || (other instanceof Project p && id != null && id.equals(p.id));
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(id);
	}

}

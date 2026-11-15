package com.tasknexus.projects.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectRole;
import com.tasknexus.shared.domain.Uuids;

/**
 * Pertenencia de un usuario a un proyecto. Es una entidad interna del agregado {@link Project}:
 * solo el proyecto la crea o la modifica (por eso los cambios son package-private).
 */
@Entity
@Table(name = "project_members")
public class Membership {

	@Id
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "project_id", nullable = false, updatable = false)
	private Project project;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ProjectRole role;

	@Column(name = "joined_at", nullable = false, updatable = false)
	private Instant joinedAt;

	protected Membership() {
		// requerido por JPA
	}

	Membership(Project project, UserId userId, ProjectRole role, Instant joinedAt) {
		this.id = Uuids.v7();
		this.project = Objects.requireNonNull(project, "project");
		this.userId = Objects.requireNonNull(userId, "userId").value();
		this.role = Objects.requireNonNull(role, "role");
		this.joinedAt = Objects.requireNonNull(joinedAt, "joinedAt");
	}

	void changeRole(ProjectRole newRole) {
		this.role = Objects.requireNonNull(newRole, "newRole");
	}

	boolean belongsTo(UserId user) {
		return userId.equals(user.value());
	}

	public UserId userId() {
		return new UserId(userId);
	}

	public ProjectRole role() {
		return role;
	}

	public Instant joinedAt() {
		return joinedAt;
	}

	@Override
	public boolean equals(Object other) {
		return this == other || (other instanceof Membership m && id != null && id.equals(m.id));
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(id);
	}

}

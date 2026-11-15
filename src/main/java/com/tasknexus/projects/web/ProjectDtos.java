package com.tasknexus.projects.web;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.tasknexus.identity.UserSummary;
import com.tasknexus.projects.ProjectRole;
import com.tasknexus.projects.application.MemberView;
import com.tasknexus.projects.application.ProjectDetails;
import com.tasknexus.projects.application.ProjectSummary;

/** Cuerpos de petición y respuesta de la API de proyectos y miembros. */
final class ProjectDtos {

	private ProjectDtos() {
	}

	record CreateProjectRequest(
			@NotBlank(message = "La clave es obligatoria") @Pattern(regexp = "^\\s*[A-Za-z][A-Za-z0-9]{1,9}\\s*$",
					message = "La clave debe tener 2–10 caracteres, empezar por letra y usar solo letras y números") String key,
			@NotBlank(message = "El nombre es obligatorio") @Size(max = 100,
					message = "El nombre admite como máximo 100 caracteres") String name,
			@Size(max = 2000, message = "La descripción admite como máximo 2000 caracteres") String description) {
	}

	record UpdateProjectRequest(
			@NotBlank(message = "El nombre es obligatorio") @Size(max = 100,
					message = "El nombre admite como máximo 100 caracteres") String name,
			@Size(max = 2000, message = "La descripción admite como máximo 2000 caracteres") String description,
			@NotNull(message = "Falta la versión del proyecto") Long version) {
	}

	record AddMemberRequest(@NotNull(message = "Elige un usuario") UUID userId,
			@NotNull(message = "Elige un rol") ProjectRole role) {
	}

	record ChangeRoleRequest(@NotNull(message = "Elige un rol") ProjectRole role) {
	}

	record TransferOwnershipRequest(@NotNull(message = "Elige el nuevo propietario") UUID userId) {
	}

	record UserRef(UUID id, String name, String email, String avatarUrl) {

		static UserRef from(UserSummary user) {
			return new UserRef(user.id().value(), user.name(), user.email(), user.avatarUrl());
		}
	}

	record ProjectSummaryResponse(UUID id, String key, String name, String description, boolean archived,
			ProjectRole myRole, long memberCount, Instant updatedAt) {

		static ProjectSummaryResponse from(ProjectSummary project) {
			return new ProjectSummaryResponse(project.id(), project.key().value(), project.name(),
					project.description(), project.archived(), project.myRole(), project.memberCount(),
					project.updatedAt());
		}
	}

	record ProjectResponse(UUID id, String key, String name, String description, boolean archived, UserRef owner,
			ProjectRole myRole, int memberCount, Instant createdAt, Instant updatedAt, long version) {

		static ProjectResponse from(ProjectDetails project) {
			return new ProjectResponse(project.id().value(), project.key(), project.name(), project.description(),
					project.archived(), UserRef.from(project.owner()), project.myRole(), project.memberCount(),
					project.createdAt(), project.updatedAt(), project.version());
		}
	}

	record MemberResponse(UserRef user, ProjectRole role, Instant joinedAt) {

		static MemberResponse from(MemberView member) {
			return new MemberResponse(UserRef.from(member.user()), member.role(), member.joinedAt());
		}
	}

}

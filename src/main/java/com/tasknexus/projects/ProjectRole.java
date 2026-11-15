package com.tasknexus.projects;

/**
 * Rol de un miembro dentro de un proyecto y la matriz de permisos asociada.
 * Parte de la API pública de projects (la usan los eventos y, más adelante, ProjectAccessApi).
 */
public enum ProjectRole {

	OWNER, ADMIN, MEMBER, VIEWER;

	public boolean canViewProject() {
		return true;
	}

	public boolean canEditTasks() {
		return this != VIEWER;
	}

	public boolean canManageMembers() {
		return this == OWNER || this == ADMIN;
	}

	public boolean canManageProject() {
		return this == OWNER;
	}

	/**
	 * Si este rol puede dar, quitar o cambiar el rol {@code target} a otro miembro. El propietario
	 * gestiona a todos (salvo el rol OWNER, que solo cambia transfiriendo la propiedad); un ADMIN solo
	 * gestiona a MEMBER y VIEWER, así no puede crear otros ADMIN ni expulsarlos.
	 */
	public boolean canAssign(ProjectRole target) {
		return switch (this) {
			case OWNER -> target != OWNER;
			case ADMIN -> target == MEMBER || target == VIEWER;
			case MEMBER, VIEWER -> false;
		};
	}

}

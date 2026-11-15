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

}

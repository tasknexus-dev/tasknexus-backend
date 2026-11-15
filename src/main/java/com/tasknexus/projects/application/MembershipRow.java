package com.tasknexus.projects.application;

import com.tasknexus.projects.ProjectRole;
import com.tasknexus.projects.domain.ProjectKey;

/** Rol de un usuario en un proyecto y estado del proyecto. La construye la consulta JPQL. */
public record MembershipRow(ProjectKey key, ProjectRole role, boolean archived) {
}

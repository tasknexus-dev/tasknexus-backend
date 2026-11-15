package com.tasknexus.projects.application;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectAccess;
import com.tasknexus.projects.ProjectAccessApi;
import com.tasknexus.projects.ProjectId;

/** Implementación de {@link ProjectAccessApi} con una consulta ligera (sin cargar el agregado). */
@Service
@Transactional(readOnly = true)
class ProjectAccessService implements ProjectAccessApi {

	private final ProjectReadModel readModel;

	ProjectAccessService(ProjectReadModel readModel) {
		this.readModel = readModel;
	}

	@Override
	public Optional<ProjectAccess> accessOf(ProjectId projectId, UserId userId) {
		return readModel.membershipOf(projectId, userId)
			.map(row -> new ProjectAccess(projectId, row.key().value(), userId, row.role(), row.archived()));
	}

}

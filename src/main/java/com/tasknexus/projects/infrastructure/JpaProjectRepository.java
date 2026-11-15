package com.tasknexus.projects.infrastructure;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.domain.Project;
import com.tasknexus.projects.domain.ProjectKey;
import com.tasknexus.projects.domain.ProjectRepository;

/** Adaptador JPA del puerto {@link ProjectRepository}. */
interface JpaProjectRepository extends Repository<Project, UUID>, ProjectRepository {

	Optional<Project> findById(UUID id);

	@Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
	@Query("select p from Project p where p.id = :id")
	Optional<Project> findWithVersionIncrementById(@Param("id") UUID id);

	boolean existsByProjectKey(ProjectKey projectKey);

	@Override
	default Optional<Project> findById(ProjectId id) {
		return findById(id.value());
	}

	@Override
	default Optional<Project> findByIdForUpdate(ProjectId id) {
		return findWithVersionIncrementById(id.value());
	}

	@Override
	default boolean existsByKey(ProjectKey key) {
		return existsByProjectKey(key);
	}

}

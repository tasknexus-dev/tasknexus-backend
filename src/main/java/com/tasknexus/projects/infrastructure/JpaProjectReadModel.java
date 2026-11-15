package com.tasknexus.projects.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.application.MembershipRow;
import com.tasknexus.projects.application.ProjectReadModel;
import com.tasknexus.projects.application.ProjectSummary;
import com.tasknexus.projects.domain.Project;

/** Adaptador JPA de {@link ProjectReadModel}: una sola consulta, sin cargar los agregados. */
interface JpaProjectReadModel extends Repository<Project, UUID>, ProjectReadModel {

	@Query("""
			select new com.tasknexus.projects.application.ProjectSummary(
			    p.id, p.projectKey, p.name, p.description, p.archived, m.role,
			    (select count(all_members) from Membership all_members where all_members.project = p),
			    p.updatedAt)
			from Project p join p.memberships m
			where m.userId = :userId and p.archived = :archived
			order by lower(p.name), p.id
			""")
	List<ProjectSummary> findSummaries(@Param("userId") UUID userId, @Param("archived") boolean archived);

	@Query("""
			select new com.tasknexus.projects.application.MembershipRow(p.projectKey, m.role, p.archived)
			from Project p join p.memberships m
			where p.id = :projectId and m.userId = :userId
			""")
	Optional<MembershipRow> findMembership(@Param("projectId") UUID projectId, @Param("userId") UUID userId);

	@Override
	default Optional<MembershipRow> membershipOf(ProjectId projectId, UserId user) {
		return findMembership(projectId.value(), user.value());
	}

	@Override
	default List<ProjectSummary> summariesFor(UserId user, boolean archived) {
		return findSummaries(user.value(), archived);
	}

}

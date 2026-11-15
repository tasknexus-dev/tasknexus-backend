package com.tasknexus.projects.application;

import java.time.Instant;

import com.tasknexus.identity.UserSummary;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.ProjectRole;

/** Ficha de un proyecto vista por uno de sus miembros. */
public record ProjectDetails(ProjectId id, String key, String name, String description, boolean archived,
		UserSummary owner, ProjectRole myRole, int memberCount, Instant createdAt, Instant updatedAt, long version) {
}

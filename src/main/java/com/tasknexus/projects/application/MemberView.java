package com.tasknexus.projects.application;

import java.time.Instant;

import com.tasknexus.identity.UserSummary;
import com.tasknexus.projects.ProjectRole;

/** Miembro de un proyecto con sus datos de usuario. */
public record MemberView(UserSummary user, ProjectRole role, Instant joinedAt) {
}

package com.tasknexus.analytics.domain;

/** Tipos de entrada del historial. Coinciden con el CHECK de {@code activity_log.action}. */
public enum ActivityAction {

	PROJECT_CREATED, PROJECT_ARCHIVED, PROJECT_RESTORED,

	MEMBER_ADDED, MEMBER_REMOVED, MEMBER_ROLE_CHANGED, OWNERSHIP_TRANSFERRED,

	TASK_CREATED, TASK_MOVED, TASK_ASSIGNED, TASK_DELETED,

	COMMENT_ADDED

}

/**
 * Contexto Projects (núcleo): agregado Project con sus Memberships y roles.
 * Los demás contextos solo acceden a través de su API pública (ProjectAccessApi).
 */
@ApplicationModule(displayName = "Projects")
package com.tasknexus.projects;

import org.springframework.modulith.ApplicationModule;

package com.tasknexus.projects.web;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tasknexus.identity.CurrentUser;
import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.application.ProjectQueries;
import com.tasknexus.projects.application.ProjectService;
import com.tasknexus.projects.web.ProjectDtos.CreateProjectRequest;
import com.tasknexus.projects.web.ProjectDtos.ProjectResponse;
import com.tasknexus.projects.web.ProjectDtos.ProjectSummaryResponse;
import com.tasknexus.projects.web.ProjectDtos.TransferOwnershipRequest;
import com.tasknexus.projects.web.ProjectDtos.UpdateProjectRequest;

/** Proyectos del usuario autenticado. Los comandos responden con la ficha actualizada. */
@RestController
@RequestMapping("/api/v1/projects")
class ProjectController {

	private final ProjectService service;

	private final ProjectQueries queries;

	ProjectController(ProjectService service, ProjectQueries queries) {
		this.service = service;
		this.queries = queries;
	}

	@GetMapping
	List<ProjectSummaryResponse> list(@CurrentUser UserId me,
			@RequestParam(name = "archived", defaultValue = "false") boolean archived) {
		return queries.myProjects(me, archived).stream().map(ProjectSummaryResponse::from).toList();
	}

	@PostMapping
	ResponseEntity<ProjectResponse> create(@CurrentUser UserId me, @Valid @RequestBody CreateProjectRequest request) {
		ProjectId id = service.create(me, request.key(), request.name(), request.description());
		return ResponseEntity.created(URI.create("/api/v1/projects/" + id)).body(details(me, id));
	}

	@GetMapping("/{id}")
	ProjectResponse get(@CurrentUser UserId me, @PathVariable UUID id) {
		return details(me, new ProjectId(id));
	}

	@PutMapping("/{id}")
	ProjectResponse update(@CurrentUser UserId me, @PathVariable UUID id,
			@Valid @RequestBody UpdateProjectRequest request) {
		ProjectId projectId = new ProjectId(id);
		service.update(me, projectId, request.name(), request.description(), request.version());
		return details(me, projectId);
	}

	@PatchMapping("/{id}/archive")
	ProjectResponse archive(@CurrentUser UserId me, @PathVariable UUID id) {
		ProjectId projectId = new ProjectId(id);
		service.archive(me, projectId);
		return details(me, projectId);
	}

	@PatchMapping("/{id}/restore")
	ProjectResponse restore(@CurrentUser UserId me, @PathVariable UUID id) {
		ProjectId projectId = new ProjectId(id);
		service.restore(me, projectId);
		return details(me, projectId);
	}

	/** El propietario anterior pasa a ADMIN. */
	@PostMapping("/{id}/ownership")
	ProjectResponse transferOwnership(@CurrentUser UserId me, @PathVariable UUID id,
			@Valid @RequestBody TransferOwnershipRequest request) {
		ProjectId projectId = new ProjectId(id);
		service.transferOwnership(me, projectId, new UserId(request.userId()));
		return details(me, projectId);
	}

	@DeleteMapping("/{id}")
	ResponseEntity<Void> delete(@CurrentUser UserId me, @PathVariable UUID id) {
		service.delete(me, new ProjectId(id));
		return ResponseEntity.noContent().build();
	}

	private ProjectResponse details(UserId me, ProjectId id) {
		return ProjectResponse.from(queries.details(me, id));
	}

}

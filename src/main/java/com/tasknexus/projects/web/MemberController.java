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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tasknexus.identity.CurrentUser;
import com.tasknexus.identity.UserId;
import com.tasknexus.projects.ProjectId;
import com.tasknexus.projects.application.ProjectQueries;
import com.tasknexus.projects.application.ProjectService;
import com.tasknexus.projects.web.ProjectDtos.AddMemberRequest;
import com.tasknexus.projects.web.ProjectDtos.ChangeRoleRequest;
import com.tasknexus.projects.web.ProjectDtos.MemberResponse;

/** Miembros de un proyecto. Un miembro puede salir del proyecto borrándose a sí mismo. */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/members")
class MemberController {

	private final ProjectService service;

	private final ProjectQueries queries;

	MemberController(ProjectService service, ProjectQueries queries) {
		this.service = service;
		this.queries = queries;
	}

	@GetMapping
	List<MemberResponse> list(@CurrentUser UserId me, @PathVariable UUID projectId) {
		return queries.members(me, new ProjectId(projectId)).stream().map(MemberResponse::from).toList();
	}

	@PostMapping
	ResponseEntity<MemberResponse> add(@CurrentUser UserId me, @PathVariable UUID projectId,
			@Valid @RequestBody AddMemberRequest request) {
		ProjectId id = new ProjectId(projectId);
		UserId member = new UserId(request.userId());
		service.addMember(me, id, member, request.role());
		return ResponseEntity.created(URI.create("/api/v1/projects/" + id + "/members/" + member))
			.body(MemberResponse.from(queries.member(me, id, member)));
	}

	@PatchMapping("/{userId}")
	MemberResponse changeRole(@CurrentUser UserId me, @PathVariable UUID projectId, @PathVariable UUID userId,
			@Valid @RequestBody ChangeRoleRequest request) {
		ProjectId id = new ProjectId(projectId);
		UserId member = new UserId(userId);
		service.changeMemberRole(me, id, member, request.role());
		return MemberResponse.from(queries.member(me, id, member));
	}

	@DeleteMapping("/{userId}")
	ResponseEntity<Void> remove(@CurrentUser UserId me, @PathVariable UUID projectId, @PathVariable UUID userId) {
		service.removeMember(me, new ProjectId(projectId), new UserId(userId));
		return ResponseEntity.noContent().build();
	}

}

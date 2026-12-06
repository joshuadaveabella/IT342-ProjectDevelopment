package edu.cit.abella.diladila.project;

import edu.cit.abella.diladila.web.Paging;
import org.springframework.web.bind.annotation.RequestParam;
import edu.cit.abella.diladila.project.ProjectDtos.InviteRequest;
import edu.cit.abella.diladila.project.ProjectDtos.InviteResult;
import edu.cit.abella.diladila.project.ProjectDtos.MemberView;
import edu.cit.abella.diladila.project.ProjectDtos.ProjectDetail;
import edu.cit.abella.diladila.project.ProjectDtos.ProjectRequest;
import edu.cit.abella.diladila.project.ProjectDtos.ProjectSummary;
import edu.cit.abella.diladila.project.ProjectDtos.RoleRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService service;

    public ProjectController(ProjectService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<ProjectSummary>> list(@RequestParam(required = false) Integer page,
                                                     @RequestParam(required = false) Integer size,
                                                     Authentication auth) {
        return Paging.of(service.list(auth.getName()), page, size);
    }

    @PostMapping
    public ResponseEntity<ProjectDetail> create(@Valid @RequestBody ProjectRequest req, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(auth.getName(), req));
    }

    @GetMapping("/{projectId}")
    public ProjectDetail get(@PathVariable Long projectId, Authentication auth) {
        return service.detail(projectId, auth.getName());
    }

    @PutMapping("/{projectId}")
    public ProjectDetail update(@PathVariable Long projectId, @Valid @RequestBody ProjectRequest req,
                                Authentication auth) {
        return service.update(projectId, auth.getName(), req);
    }

    @PostMapping("/{projectId}/archive")
    public ProjectDetail archive(@PathVariable Long projectId, Authentication auth) {
        return service.archive(projectId, auth.getName());
    }

    @PostMapping("/{projectId}/restore")
    public ProjectDetail restore(@PathVariable Long projectId, Authentication auth) {
        return service.restore(projectId, auth.getName());
    }

    @DeleteMapping("/{projectId}/invitations/{invitationId}")
    public ResponseEntity<Void> cancelInvitation(@PathVariable Long projectId, @PathVariable Long invitationId,
                                                 Authentication auth) {
        service.cancelInvitation(projectId, auth.getName(), invitationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{projectId}/invitations")
    public InviteResult invite(@PathVariable Long projectId, @Valid @RequestBody InviteRequest req,
                               Authentication auth) {
        return service.invite(projectId, auth.getName(), req);
    }

    @PutMapping("/{projectId}/members/{userId}")
    public MemberView changeRole(@PathVariable Long projectId, @PathVariable Long userId,
                                 @Valid @RequestBody RoleRequest req, Authentication auth) {
        return service.changeRole(projectId, auth.getName(), userId, req.role());
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    public ResponseEntity<Void> removeMember(@PathVariable Long projectId, @PathVariable Long userId,
                                             Authentication auth) {
        service.removeMember(projectId, auth.getName(), userId);
        return ResponseEntity.noContent().build();
    }
}

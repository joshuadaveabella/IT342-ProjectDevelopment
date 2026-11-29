package edu.cit.abella.diladila.project;

import edu.cit.abella.diladila.user.AppUser;
import edu.cit.abella.diladila.user.AppUserRepository;
import edu.cit.abella.diladila.web.ConflictException;
import edu.cit.abella.diladila.web.ForbiddenOperationException;
import edu.cit.abella.diladila.web.NotFoundException;
import org.springframework.stereotype.Component;

/**
 * The one place that decides who may touch a project (SRS FR-005, FR-006).
 * Non-members get 403, non-leads get 403 on lead-only operations, archived projects are read-only.
 */
@Component
public class ProjectAccess {

    private final AppUserRepository users;
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;

    public ProjectAccess(AppUserRepository users, ProjectRepository projects, ProjectMemberRepository members) {
        this.users = users;
        this.projects = projects;
        this.members = members;
    }

    public AppUser user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow();
    }

    public ProjectMember requireMember(Long projectId, String email) {
        AppUser user = user(email);
        if (!projects.existsById(projectId)) {
            throw new NotFoundException("Project not found.");
        }
        return members.findMembership(projectId, user.getId())
                .orElseThrow(() -> new ForbiddenOperationException("You are not a member of this project."));
    }

    public ProjectMember requireLead(Long projectId, String email) {
        ProjectMember m = requireMember(projectId, email);
        if (!m.isLead()) {
            throw new ForbiddenOperationException("Only a project lead can do this.");
        }
        return m;
    }

    public void requireWritable(Project project) {
        if (project.isArchived()) {
            throw new ConflictException("This project is archived and read-only.");
        }
    }
}

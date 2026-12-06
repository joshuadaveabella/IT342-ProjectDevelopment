package edu.cit.abella.diladila.project;

import edu.cit.abella.diladila.project.ProjectDtos.InvitationView;
import edu.cit.abella.diladila.project.ProjectDtos.InviteRequest;
import edu.cit.abella.diladila.project.ProjectDtos.InviteResult;
import edu.cit.abella.diladila.project.ProjectDtos.MemberView;
import edu.cit.abella.diladila.project.ProjectDtos.ProjectDetail;
import edu.cit.abella.diladila.project.ProjectDtos.ProjectRequest;
import edu.cit.abella.diladila.project.ProjectDtos.ProjectSummary;
import edu.cit.abella.diladila.task.TaskRepository;
import edu.cit.abella.diladila.task.TaskStatus;
import edu.cit.abella.diladila.user.AppUser;
import edu.cit.abella.diladila.user.AppUserRepository;
import edu.cit.abella.diladila.user.Role;
import edu.cit.abella.diladila.web.ConflictException;
import edu.cit.abella.diladila.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class ProjectService {

    private final ProjectAccess access;
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final ProjectInvitationRepository invitations;
    private final AppUserRepository users;
    private final TaskRepository tasks;

    public ProjectService(ProjectAccess access, ProjectRepository projects, ProjectMemberRepository members,
                          ProjectInvitationRepository invitations, AppUserRepository users, TaskRepository tasks) {
        this.access = access;
        this.projects = projects;
        this.members = members;
        this.invitations = invitations;
        this.users = users;
        this.tasks = tasks;
    }

    /** FR-007 and FR-004: the creator becomes the project's LEAD. */
    @Transactional
    public ProjectDetail create(String email, ProjectRequest req) {
        AppUser user = access.user(email);
        Project project = projects.save(new Project(req.name().trim(), blankToNull(req.description()), user));
        members.save(new ProjectMember(project, user, Role.LEAD));
        return detail(project.getId(), email);
    }

    @Transactional(readOnly = true)
    public List<ProjectSummary> list(String email) {
        AppUser user = access.user(email);
        List<ProjectSummary> result = new ArrayList<>();
        for (ProjectMember m : members.findByUser(user.getId())) {
            Project p = m.getProject();
            result.add(new ProjectSummary(p.getId(), p.getName(), p.getDescription(), p.isArchived(), m.getRole(),
                    members.countByProject(p.getId()),
                    tasks.countByProject(p.getId()),
                    tasks.countByProjectAndStatus(p.getId(), TaskStatus.DONE)));
        }
        result.sort(Comparator.comparing(ProjectSummary::name, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    @Transactional(readOnly = true)
    public ProjectDetail detail(Long projectId, String email) {
        ProjectMember me = access.requireMember(projectId, email);
        Project p = me.getProject();
        List<MemberView> memberViews = new ArrayList<>();
        for (ProjectMember m : members.findByProject(projectId)) {
            memberViews.add(toView(m));
        }
        List<InvitationView> invitationViews = new ArrayList<>();
        if (me.isLead()) {
            for (ProjectInvitation i : invitations.findByProject(projectId)) {
                invitationViews.add(new InvitationView(i.getId(), i.getEmail(), i.getCreatedAt()));
            }
        }
        return new ProjectDetail(p.getId(), p.getName(), p.getDescription(), p.isArchived(), me.getRole(),
                memberViews, invitationViews);
    }

    /** FR-010 */
    @Transactional
    public ProjectDetail update(Long projectId, String email, ProjectRequest req) {
        ProjectMember me = access.requireLead(projectId, email);
        access.requireWritable(me.getProject());
        me.getProject().edit(req.name().trim(), blankToNull(req.description()));
        projects.save(me.getProject());
        return detail(projectId, email);
    }

    /** FR-010: an archived project becomes read-only. */
    @Transactional
    public ProjectDetail archive(Long projectId, String email) {
        ProjectMember me = access.requireLead(projectId, email);
        me.getProject().archive();
        projects.save(me.getProject());
        return detail(projectId, email);
    }

    /** ISS-05: a lead can reopen an archived project. */
    @Transactional
    public ProjectDetail restore(Long projectId, String email) {
        ProjectMember me = access.requireLead(projectId, email);
        me.getProject().restore();
        projects.save(me.getProject());
        return detail(projectId, email);
    }

    /** ISS-05: a lead can cancel an invitation that has not been used yet. */
    @Transactional
    public void cancelInvitation(Long projectId, String email, Long invitationId) {
        ProjectMember me = access.requireLead(projectId, email);
        access.requireWritable(me.getProject());
        ProjectInvitation inv = invitations.findByProject(projectId).stream()
                .filter(i -> i.getId().equals(invitationId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Invitation not found."));
        invitations.delete(inv);
    }

    /** FR-008: add the person now if they have an account, otherwise keep a pending invitation. */
    @Transactional
    public InviteResult invite(Long projectId, String email, InviteRequest req) {
        ProjectMember me = access.requireLead(projectId, email);
        Project project = me.getProject();
        access.requireWritable(project);

        String target = req.email().trim().toLowerCase();
        Optional<AppUser> existing = users.findByEmailIgnoreCase(target);
        if (existing.isPresent()) {
            if (members.findMembership(projectId, existing.get().getId()).isPresent()) {
                throw new ConflictException("That person is already a member of this project.");
            }
            members.save(new ProjectMember(project, existing.get(), Role.MEMBER));
            return new InviteResult("ADDED", existing.get().getFullName() + " was added to the project as a member.");
        }
        if (invitations.findByProjectAndEmail(projectId, target).isPresent()) {
            return new InviteResult("PENDING", "An invitation for " + target + " is already waiting.");
        }
        invitations.save(new ProjectInvitation(project, target, me.getUser()));
        return new InviteResult("PENDING",
                target + " has no account yet. They join this project automatically when they register with that email.");
    }

    /** Called after registration so earlier invitations take effect (FR-008). */
    @Transactional
    public void applyInvitations(AppUser newUser) {
        for (ProjectInvitation i : invitations.findByEmailAddress(newUser.getEmail())) {
            Long pid = i.getProject().getId();
            if (members.findMembership(pid, newUser.getId()).isEmpty()) {
                members.save(new ProjectMember(i.getProject(), newUser, Role.MEMBER));
            }
            invitations.delete(i);
        }
    }

    /** FR-009 */
    @Transactional
    public MemberView changeRole(Long projectId, String email, Long userId, Role newRole) {
        ProjectMember me = access.requireLead(projectId, email);
        access.requireWritable(me.getProject());
        ProjectMember target = members.findMembership(projectId, userId)
                .orElseThrow(() -> new NotFoundException("Member not found."));
        if (target.isLead() && newRole != Role.LEAD && members.countByProjectAndRole(projectId, Role.LEAD) <= 1) {
            throw new ConflictException("A project must keep at least one lead.");
        }
        target.setRole(newRole);
        return toView(members.save(target));
    }

    /** FR-009, and FR-012: a member who owns tasks cannot be removed until the tasks are reassigned. */
    @Transactional
    public void removeMember(Long projectId, String email, Long userId) {
        ProjectMember me = access.requireLead(projectId, email);
        access.requireWritable(me.getProject());
        ProjectMember target = members.findMembership(projectId, userId)
                .orElseThrow(() -> new NotFoundException("Member not found."));
        if (target.isLead() && members.countByProjectAndRole(projectId, Role.LEAD) <= 1) {
            throw new ConflictException("A project must keep at least one lead.");
        }
        if (tasks.countByProjectAndOwner(projectId, userId) > 0) {
            throw new ConflictException("Reassign this member's tasks before removing them.");
        }
        members.delete(target);
    }

    private static MemberView toView(ProjectMember m) {
        AppUser u = m.getUser();
        return new MemberView(u.getId(), u.getFullName(), u.getEmail(), u.getAvatarUrl(), m.getRole());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

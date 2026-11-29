package edu.cit.abella.diladila.project;

import edu.cit.abella.diladila.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** Request and response shapes for the project endpoints. */
public final class ProjectDtos {

    private ProjectDtos() {
    }

    public record ProjectRequest(
            @NotBlank(message = "Project name is required")
            @Size(max = 100, message = "Project name must be at most 100 characters")
            String name,

            @Size(max = 1000, message = "Description must be at most 1000 characters")
            String description) {
    }

    public record InviteRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Enter a valid email address")
            @Size(max = 150, message = "Email must be at most 150 characters")
            String email) {
    }

    public record RoleRequest(@NotNull(message = "Role is required") Role role) {
    }

    public record MemberView(Long userId, String fullName, String email, String avatarUrl, Role role) {
    }

    public record InvitationView(Long id, String email, Instant createdAt) {
    }

    public record ProjectSummary(Long id, String name, String description, boolean archived, Role myRole,
                                 long memberCount, long taskCount, long doneCount) {
    }

    public record ProjectDetail(Long id, String name, String description, boolean archived, Role myRole,
                                List<MemberView> members, List<InvitationView> invitations) {
    }

    public record InviteResult(String status, String message) {
    }
}

package edu.cit.abella.diladila.project;

import edu.cit.abella.diladila.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/** An invitation for an email address with no account yet. It is applied when that person registers. */
@Entity
@Table(name = "project_invitations",
        uniqueConstraints = @UniqueConstraint(name = "uk_project_invitation", columnNames = {"project_id", "email"}))
public class ProjectInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @ManyToOne(optional = false)
    @JoinColumn(name = "invited_by", nullable = false)
    private AppUser invitedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProjectInvitation() {
        // JPA
    }

    public ProjectInvitation(Project project, String email, AppUser invitedBy) {
        this.project = project;
        this.email = email;
        this.invitedBy = invitedBy;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public Project getProject() { return project; }
    public String getEmail() { return email; }
    public AppUser getInvitedBy() { return invitedBy; }
    public Instant getCreatedAt() { return createdAt; }
}

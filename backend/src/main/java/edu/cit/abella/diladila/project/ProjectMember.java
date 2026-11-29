package edu.cit.abella.diladila.project;

import edu.cit.abella.diladila.user.AppUser;
import edu.cit.abella.diladila.user.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/** A user's membership of one project, with exactly one role in that project (SRS FR-004). */
@Entity
@Table(name = "project_members",
        uniqueConstraints = @UniqueConstraint(name = "uk_project_member", columnNames = {"project_id", "user_id"}))
public class ProjectMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Role role;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    protected ProjectMember() {
        // JPA
    }

    public ProjectMember(Project project, AppUser user, Role role) {
        this.project = project;
        this.user = user;
        this.role = role;
    }

    @PrePersist
    void onCreate() {
        if (joinedAt == null) {
            joinedAt = Instant.now();
        }
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isLead() {
        return role == Role.LEAD;
    }

    public Long getId() { return id; }
    public Project getProject() { return project; }
    public AppUser getUser() { return user; }
    public Role getRole() { return role; }
    public Instant getJoinedAt() { return joinedAt; }
}

package edu.cit.abella.diladila.task;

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

import java.time.Instant;

@Entity
@Table(name = "task_comments")
public class TaskComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @ManyToOne(optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private AppUser author;

    @Column(name = "body", nullable = false, length = 2000)
    private String body;

    /** A comment marked as a decision appears in the project's Decision Log (FR-023, FR-024). */
    @Column(name = "decision", nullable = false)
    private boolean decision;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "edited_at")
    private Instant editedAt;

    protected TaskComment() {
        // JPA
    }

    public TaskComment(Task task, AppUser author, String body) {
        this.task = task;
        this.author = author;
        this.body = body;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public void edit(String newBody) {
        this.body = newBody;
        this.editedAt = Instant.now();
    }

    public void setDecision(boolean decision) {
        this.decision = decision;
    }

    public Long getId() { return id; }
    public Task getTask() { return task; }
    public AppUser getAuthor() { return author; }
    public String getBody() { return body; }
    public boolean isDecision() { return decision; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getEditedAt() { return editedAt; }
}

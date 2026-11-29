package edu.cit.abella.diladila.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Request and response shapes for tasks, comments, decisions and the dashboard. */
public final class TaskDtos {

    private TaskDtos() {
    }

    /** ownerId is checked in the service so a missing or non-member owner gives HTTP 422 (FR-012). */
    public record TaskRequest(
            @NotBlank(message = "Title is required")
            @Size(max = 150, message = "Title must be at most 150 characters")
            String title,

            @Size(max = 2000, message = "Description must be at most 2000 characters")
            String description,

            LocalDate dueDate,
            Long ownerId,
            Priority priority) {
    }

    public record StatusRequest(@NotNull(message = "Status is required") TaskStatus status) {
    }

    public record TaskView(Long id, Long projectId, String title, String description, LocalDate dueDate,
                           TaskStatus status, Priority priority, Long ownerId, String ownerName,
                           String ownerAvatarUrl, boolean overdue, Instant createdAt, Instant updatedAt) {
    }

    public record HistoryView(Long id, TaskStatus oldStatus, TaskStatus newStatus, String changedBy,
                              Instant changedAt) {
    }

    public record TaskDetail(TaskView task, List<HistoryView> history, boolean canChangeStatus, boolean canEdit) {
    }

    public record CommentRequest(
            @NotBlank(message = "Comment cannot be empty")
            @Size(max = 2000, message = "Comment must be at most 2000 characters")
            String body) {
    }

    public record DecisionRequest(boolean decision) {
    }

    public record CommentView(Long id, Long authorId, String authorName, String authorAvatarUrl, String body,
                              boolean decision, Instant createdAt, Instant editedAt, boolean canEdit,
                              boolean canDelete, boolean canMarkDecision) {
    }

    public record DecisionView(Long commentId, Long taskId, String taskTitle, String authorName, String body,
                               Instant createdAt) {
    }

    public record OverdueView(Long taskId, String title, String ownerName, long daysOverdue) {
    }

    public record MemberLoad(Long userId, String fullName, long openTasks, long overdueTasks) {
    }

    public record DashboardView(long totalTasks, Map<String, Long> byStatus, double completionRate,
                                List<OverdueView> overdue, List<MemberLoad> members) {
    }
}

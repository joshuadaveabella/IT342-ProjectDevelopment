package edu.cit.abella.diladila.task;

import edu.cit.abella.diladila.project.ProjectAccess;
import edu.cit.abella.diladila.project.ProjectMember;
import edu.cit.abella.diladila.project.ProjectMemberRepository;
import edu.cit.abella.diladila.task.TaskDtos.HistoryView;
import edu.cit.abella.diladila.task.TaskDtos.TaskDetail;
import edu.cit.abella.diladila.task.TaskDtos.TaskRequest;
import edu.cit.abella.diladila.task.TaskDtos.TaskView;
import edu.cit.abella.diladila.user.AppUser;
import edu.cit.abella.diladila.web.ForbiddenOperationException;
import edu.cit.abella.diladila.web.NotFoundException;
import edu.cit.abella.diladila.web.UnprocessableException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class TaskService {

    private final ProjectAccess access;
    private final ProjectMemberRepository members;
    private final TaskRepository tasks;
    private final TaskStatusHistoryRepository history;
    private final TaskCommentRepository comments;

    public TaskService(ProjectAccess access, ProjectMemberRepository members, TaskRepository tasks,
                       TaskStatusHistoryRepository history, TaskCommentRepository comments) {
        this.access = access;
        this.members = members;
        this.tasks = tasks;
        this.history = history;
        this.comments = comments;
    }

    /** FR-011, FR-012, FR-019: only a LEAD creates tasks; the owner must be a member. */
    @Transactional
    public TaskView create(Long projectId, String email, TaskRequest req) {
        ProjectMember me = access.requireLead(projectId, email);
        access.requireWritable(me.getProject());
        AppUser owner = resolveOwner(projectId, req.ownerId());

        Task task = new Task(me.getProject(), req.title().trim(), blankToNull(req.description()), req.dueDate(),
                req.priority(), owner, me.getUser());
        task = tasks.save(task);
        history.save(new TaskStatusHistory(task, null, TaskStatus.TO_DO, me.getUser()));
        return toView(task);
    }

    /** FR-013, FR-017: the board data, with optional filters. */
    @Transactional(readOnly = true)
    public List<TaskView> list(Long projectId, String email, Long ownerId, TaskStatus status,
                               LocalDate from, LocalDate to, String keyword) {
        access.requireMember(projectId, email);
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

        List<Task> found = new ArrayList<>();
        for (Task t : tasks.findByProject(projectId)) {
            if (ownerId != null && !ownerId.equals(t.getOwner().getId())) continue;
            if (status != null && t.getStatus() != status) continue;
            if (from != null && (t.getDueDate() == null || t.getDueDate().isBefore(from))) continue;
            if (to != null && (t.getDueDate() == null || t.getDueDate().isAfter(to))) continue;
            if (!q.isEmpty() && !t.getTitle().toLowerCase(Locale.ROOT).contains(q)) continue;
            found.add(t);
        }
        found.sort(Comparator.comparing(Task::getDueDate, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
                .thenComparing(Task::getId));

        List<TaskView> views = new ArrayList<>();
        for (Task t : found) {
            views.add(toView(t));
        }
        return views;
    }

    @Transactional(readOnly = true)
    public TaskDetail get(Long projectId, Long taskId, String email) {
        ProjectMember me = access.requireMember(projectId, email);
        Task task = find(projectId, taskId);
        List<HistoryView> historyViews = new ArrayList<>();
        for (TaskStatusHistory h : history.findByTask(taskId)) {
            historyViews.add(new HistoryView(h.getId(), h.getOldStatus(), h.getNewStatus(),
                    h.getChangedBy().getFullName(), h.getChangedAt()));
        }
        boolean writable = !task.getProject().isArchived();
        boolean canStatus = writable && canChangeStatus(me, task);
        return new TaskDetail(toView(task), historyViews, canStatus, writable && me.isLead());
    }

    /** FR-015, FR-016: a LEAD edits a task and may move it to another member. */
    @Transactional
    public TaskView update(Long projectId, Long taskId, String email, TaskRequest req) {
        ProjectMember me = access.requireLead(projectId, email);
        access.requireWritable(me.getProject());
        Task task = find(projectId, taskId);
        AppUser owner = resolveOwner(projectId, req.ownerId());
        task.edit(req.title().trim(), blankToNull(req.description()), req.dueDate(), req.priority(), owner);
        return toView(tasks.save(task));
    }

    /** FR-014, FR-018: the owner or a LEAD changes the status; everyone else gets 403. */
    @Transactional
    public TaskView changeStatus(Long projectId, Long taskId, String email, TaskStatus newStatus) {
        ProjectMember me = access.requireMember(projectId, email);
        access.requireWritable(me.getProject());
        Task task = find(projectId, taskId);
        if (!canChangeStatus(me, task)) {
            throw new ForbiddenOperationException("Only the task owner or a project lead can change the status.");
        }
        TaskStatus old = task.getStatus();
        if (old != newStatus) {
            task.setStatus(newStatus);
            tasks.save(task);
            history.save(new TaskStatusHistory(task, old, newStatus, me.getUser()));
        }
        return toView(task);
    }

    /** FR-016 */
    @Transactional
    public void delete(Long projectId, Long taskId, String email) {
        ProjectMember me = access.requireLead(projectId, email);
        access.requireWritable(me.getProject());
        Task task = find(projectId, taskId);
        comments.deleteByTask(taskId);
        history.deleteByTask(taskId);
        tasks.delete(task);
    }

    // ---- helpers ----

    Task find(Long projectId, Long taskId) {
        return tasks.findInProject(taskId, projectId).orElseThrow(() -> new NotFoundException("Task not found."));
    }

    private AppUser resolveOwner(Long projectId, Long ownerId) {
        if (ownerId == null) {
            throw new UnprocessableException("ownerId", "Every task needs an owner.");
        }
        return members.findMembership(projectId, ownerId)
                .map(ProjectMember::getUser)
                .orElseThrow(() -> new UnprocessableException("ownerId", "The owner must be a member of this project."));
    }

    private static boolean canChangeStatus(ProjectMember me, Task task) {
        return me.isLead() || task.getOwner().getId().equals(me.getUser().getId());
    }

    static TaskView toView(Task t) {
        AppUser o = t.getOwner();
        return new TaskView(t.getId(), t.getProject().getId(), t.getTitle(), t.getDescription(), t.getDueDate(),
                t.getStatus(), t.getPriority(), o.getId(), o.getFullName(), o.getAvatarUrl(),
                t.isOverdue(LocalDate.now()), t.getCreatedAt(), t.getUpdatedAt());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

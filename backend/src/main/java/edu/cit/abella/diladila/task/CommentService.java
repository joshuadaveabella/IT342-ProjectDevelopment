package edu.cit.abella.diladila.task;

import edu.cit.abella.diladila.project.ProjectAccess;
import edu.cit.abella.diladila.project.ProjectMember;
import edu.cit.abella.diladila.task.TaskDtos.CommentView;
import edu.cit.abella.diladila.task.TaskDtos.DecisionView;
import edu.cit.abella.diladila.user.AppUser;
import edu.cit.abella.diladila.web.ForbiddenOperationException;
import edu.cit.abella.diladila.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Task discussion and the decision log (SRS feature F4). */
@Service
public class CommentService {

    private final ProjectAccess access;
    private final TaskRepository tasks;
    private final TaskCommentRepository comments;

    public CommentService(ProjectAccess access, TaskRepository tasks, TaskCommentRepository comments) {
        this.access = access;
        this.tasks = tasks;
        this.comments = comments;
    }

    /** FR-021: chronological order. */
    @Transactional(readOnly = true)
    public List<CommentView> list(Long projectId, Long taskId, String email) {
        ProjectMember me = access.requireMember(projectId, email);
        Task task = task(projectId, taskId);
        boolean writable = !task.getProject().isArchived();
        List<CommentView> views = new ArrayList<>();
        for (TaskComment c : comments.findByTask(taskId)) {
            views.add(toView(c, me, writable));
        }
        return views;
    }

    /** FR-020: any member can comment. */
    @Transactional
    public CommentView add(Long projectId, Long taskId, String email, String body) {
        ProjectMember me = access.requireMember(projectId, email);
        access.requireWritable(me.getProject());
        Task task = task(projectId, taskId);
        TaskComment saved = comments.save(new TaskComment(task, me.getUser(), body.trim()));
        return toView(saved, me, true);
    }

    /** FR-022 */
    @Transactional
    public CommentView edit(Long projectId, Long taskId, Long commentId, String email, String body) {
        ProjectMember me = access.requireMember(projectId, email);
        access.requireWritable(me.getProject());
        TaskComment c = comment(projectId, taskId, commentId);
        if (!isAuthor(c, me)) {
            throw new ForbiddenOperationException("Only the author can edit a comment.");
        }
        c.edit(body.trim());
        return toView(comments.save(c), me, true);
    }

    /** FR-022: the author, or a LEAD, can delete. */
    @Transactional
    public void delete(Long projectId, Long taskId, Long commentId, String email) {
        ProjectMember me = access.requireMember(projectId, email);
        access.requireWritable(me.getProject());
        TaskComment c = comment(projectId, taskId, commentId);
        if (!isAuthor(c, me) && !me.isLead()) {
            throw new ForbiddenOperationException("Only the author or a project lead can delete a comment.");
        }
        comments.delete(c);
    }

    /** FR-023 */
    @Transactional
    public CommentView setDecision(Long projectId, Long taskId, Long commentId, String email, boolean decision) {
        ProjectMember me = access.requireMember(projectId, email);
        access.requireWritable(me.getProject());
        TaskComment c = comment(projectId, taskId, commentId);
        if (!isAuthor(c, me) && !me.isLead()) {
            throw new ForbiddenOperationException("Only the author or a project lead can mark a decision.");
        }
        c.setDecision(decision);
        return toView(comments.save(c), me, true);
    }

    /** FR-024: the Decision Log with keyword search. */
    @Transactional(readOnly = true)
    public List<DecisionView> decisions(Long projectId, String email, String keyword) {
        access.requireMember(projectId, email);
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<DecisionView> views = new ArrayList<>();
        for (TaskComment c : comments.findDecisions(projectId)) {
            String title = c.getTask().getTitle();
            if (!q.isEmpty() && !c.getBody().toLowerCase(Locale.ROOT).contains(q)
                    && !title.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            views.add(new DecisionView(c.getId(), c.getTask().getId(), title, c.getAuthor().getFullName(),
                    c.getBody(), c.getCreatedAt()));
        }
        return views;
    }

    // ---- helpers ----

    private Task task(Long projectId, Long taskId) {
        return tasks.findInProject(taskId, projectId).orElseThrow(() -> new NotFoundException("Task not found."));
    }

    private TaskComment comment(Long projectId, Long taskId, Long commentId) {
        task(projectId, taskId);
        return comments.findInTask(commentId, taskId).orElseThrow(() -> new NotFoundException("Comment not found."));
    }

    private static boolean isAuthor(TaskComment c, ProjectMember me) {
        return c.getAuthor().getId().equals(me.getUser().getId());
    }

    private static CommentView toView(TaskComment c, ProjectMember me, boolean writable) {
        AppUser a = c.getAuthor();
        boolean author = isAuthor(c, me);
        boolean authorOrLead = author || me.isLead();
        return new CommentView(c.getId(), a.getId(), a.getFullName(), a.getAvatarUrl(), c.getBody(), c.isDecision(),
                c.getCreatedAt(), c.getEditedAt(), writable && author, writable && authorOrLead,
                writable && authorOrLead);
    }
}

package edu.cit.abella.diladila.task;

import edu.cit.abella.diladila.web.Paging;
import edu.cit.abella.diladila.task.TaskDtos.CommentRequest;
import edu.cit.abella.diladila.task.TaskDtos.CommentView;
import edu.cit.abella.diladila.task.TaskDtos.DashboardView;
import edu.cit.abella.diladila.task.TaskDtos.DecisionRequest;
import edu.cit.abella.diladila.task.TaskDtos.DecisionView;
import edu.cit.abella.diladila.task.TaskDtos.StatusRequest;
import edu.cit.abella.diladila.task.TaskDtos.TaskDetail;
import edu.cit.abella.diladila.task.TaskDtos.TaskRequest;
import edu.cit.abella.diladila.task.TaskDtos.TaskView;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Tasks, comments, decision log and dashboard of one project. Every call is checked against project membership. */
@RestController
@RequestMapping("/api/projects/{projectId}")
public class TaskController {

    private final TaskService tasks;
    private final CommentService comments;
    private final DashboardService dashboard;

    public TaskController(TaskService tasks, CommentService comments, DashboardService dashboard) {
        this.tasks = tasks;
        this.comments = comments;
        this.dashboard = dashboard;
    }

    // ---- tasks ----

    @PostMapping("/tasks")
    public ResponseEntity<TaskView> createTask(@PathVariable Long projectId, @Valid @RequestBody TaskRequest req,
                                               Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tasks.create(projectId, auth.getName(), req));
    }

    @GetMapping("/tasks")
    public ResponseEntity<List<TaskView>> listTasks(@PathVariable Long projectId,
                                    @RequestParam(required = false) Integer page,
                                    @RequestParam(required = false) Integer size,
                                    @RequestParam(required = false) Long owner,
                                    @RequestParam(required = false) TaskStatus status,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                    @RequestParam(required = false) String q,
                                    Authentication auth) {
        return Paging.of(tasks.list(projectId, auth.getName(), owner, status, from, to, q), page, size);
    }

    @GetMapping("/tasks/{taskId}")
    public TaskDetail getTask(@PathVariable Long projectId, @PathVariable Long taskId, Authentication auth) {
        return tasks.get(projectId, taskId, auth.getName());
    }

    @PutMapping("/tasks/{taskId}")
    public TaskView updateTask(@PathVariable Long projectId, @PathVariable Long taskId,
                               @Valid @RequestBody TaskRequest req, Authentication auth) {
        return tasks.update(projectId, taskId, auth.getName(), req);
    }

    @PatchMapping("/tasks/{taskId}/status")
    public TaskView changeStatus(@PathVariable Long projectId, @PathVariable Long taskId,
                                 @Valid @RequestBody StatusRequest req, Authentication auth) {
        return tasks.changeStatus(projectId, taskId, auth.getName(), req.status());
    }

    @DeleteMapping("/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(@PathVariable Long projectId, @PathVariable Long taskId,
                                           Authentication auth) {
        tasks.delete(projectId, taskId, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // ---- comments ----

    @GetMapping("/tasks/{taskId}/comments")
    public ResponseEntity<List<CommentView>> listComments(@PathVariable Long projectId, @PathVariable Long taskId,
                                          @RequestParam(required = false) Integer page,
                                          @RequestParam(required = false) Integer size,
                                          Authentication auth) {
        return Paging.of(comments.list(projectId, taskId, auth.getName()), page, size);
    }

    @PostMapping("/tasks/{taskId}/comments")
    public ResponseEntity<CommentView> addComment(@PathVariable Long projectId, @PathVariable Long taskId,
                                                  @Valid @RequestBody CommentRequest req, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(comments.add(projectId, taskId, auth.getName(), req.body()));
    }

    @PutMapping("/tasks/{taskId}/comments/{commentId}")
    public CommentView editComment(@PathVariable Long projectId, @PathVariable Long taskId,
                                   @PathVariable Long commentId, @Valid @RequestBody CommentRequest req,
                                   Authentication auth) {
        return comments.edit(projectId, taskId, commentId, auth.getName(), req.body());
    }

    @DeleteMapping("/tasks/{taskId}/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(@PathVariable Long projectId, @PathVariable Long taskId,
                                              @PathVariable Long commentId, Authentication auth) {
        comments.delete(projectId, taskId, commentId, auth.getName());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/tasks/{taskId}/comments/{commentId}/decision")
    public CommentView setDecision(@PathVariable Long projectId, @PathVariable Long taskId,
                                   @PathVariable Long commentId, @RequestBody DecisionRequest req,
                                   Authentication auth) {
        return comments.setDecision(projectId, taskId, commentId, auth.getName(), req.decision());
    }

    // ---- decision log and dashboard ----

    @GetMapping("/decisions")
    public ResponseEntity<List<DecisionView>> decisions(@PathVariable Long projectId,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) Integer page,
                                        @RequestParam(required = false) Integer size,
                                        Authentication auth) {
        return Paging.of(comments.decisions(projectId, auth.getName(), q), page, size);
    }

    @GetMapping("/dashboard")
    public DashboardView getDashboard(@PathVariable Long projectId, Authentication auth) {
        return dashboard.dashboard(projectId, auth.getName());
    }

    @GetMapping("/dashboard.csv")
    public ResponseEntity<String> exportDashboard(@PathVariable Long projectId, Authentication auth) {
        String csv = dashboard.csv(projectId, auth.getName());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"dashboard-" + projectId + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}

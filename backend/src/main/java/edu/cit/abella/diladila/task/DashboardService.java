package edu.cit.abella.diladila.task;

import edu.cit.abella.diladila.project.ProjectAccess;
import edu.cit.abella.diladila.project.ProjectMember;
import edu.cit.abella.diladila.project.ProjectMemberRepository;
import edu.cit.abella.diladila.task.TaskDtos.DashboardView;
import edu.cit.abella.diladila.task.TaskDtos.MemberLoad;
import edu.cit.abella.diladila.task.TaskDtos.OverdueView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Progress dashboard (SRS feature F7): FR-039, FR-040, FR-041 and the CSV export FR-042. */
@Service
public class DashboardService {

    private final ProjectAccess access;
    private final ProjectMemberRepository members;
    private final TaskRepository tasks;

    public DashboardService(ProjectAccess access, ProjectMemberRepository members, TaskRepository tasks) {
        this.access = access;
        this.members = members;
        this.tasks = tasks;
    }

    @Transactional(readOnly = true)
    public DashboardView dashboard(Long projectId, String email) {
        access.requireMember(projectId, email);
        return build(projectId);
    }

    /** FR-042: LEAD only. Cells that start with = + - @ are prefixed so spreadsheets do not run them as formulas. */
    @Transactional(readOnly = true)
    public String csv(Long projectId, String email) {
        access.requireLead(projectId, email);
        DashboardView d = build(projectId);
        StringBuilder sb = new StringBuilder();
        sb.append("Section,Name,Value,Extra\n");
        sb.append(row("Summary", "Total tasks", String.valueOf(d.totalTasks()), ""));
        for (Map.Entry<String, Long> e : d.byStatus().entrySet()) {
            sb.append(row("Status", e.getKey(), String.valueOf(e.getValue()), ""));
        }
        sb.append(row("Summary", "Completion rate (%)", String.valueOf(d.completionRate()), ""));
        for (OverdueView o : d.overdue()) {
            sb.append(row("Overdue", o.title(), String.valueOf(o.daysOverdue()) + " days", o.ownerName()));
        }
        for (MemberLoad m : d.members()) {
            sb.append(row("Member", m.fullName(), "open " + m.openTasks(), "overdue " + m.overdueTasks()));
        }
        return sb.toString();
    }

    private DashboardView build(Long projectId) {
        LocalDate today = LocalDate.now();
        List<Task> all = tasks.findByProject(projectId);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (TaskStatus s : TaskStatus.values()) {
            byStatus.put(s.name(), 0L);
        }
        List<OverdueView> overdue = new ArrayList<>();
        for (Task t : all) {
            byStatus.merge(t.getStatus().name(), 1L, Long::sum);
            if (t.isOverdue(today)) {
                overdue.add(new OverdueView(t.getId(), t.getTitle(), t.getOwner().getFullName(),
                        ChronoUnit.DAYS.between(t.getDueDate(), today)));
            }
        }
        overdue.sort(Comparator.comparingLong(OverdueView::daysOverdue).reversed());

        long total = all.size();
        long done = byStatus.get(TaskStatus.DONE.name());
        double rate = total == 0 ? 0.0 : Math.round(done * 1000.0 / total) / 10.0;

        List<MemberLoad> loads = new ArrayList<>();
        for (ProjectMember m : members.findByProject(projectId)) {
            long open = 0;
            long late = 0;
            for (Task t : all) {
                if (t.getOwner().getId().equals(m.getUser().getId()) && t.getStatus() != TaskStatus.DONE) {
                    open++;
                    if (t.isOverdue(today)) late++;
                }
            }
            loads.add(new MemberLoad(m.getUser().getId(), m.getUser().getFullName(), open, late));
        }
        return new DashboardView(total, byStatus, rate, overdue, loads);
    }

    private static String row(String a, String b, String c, String d) {
        return cell(a) + "," + cell(b) + "," + cell(c) + "," + cell(d) + "\n";
    }

    private static String cell(String value) {
        String v = value == null ? "" : value;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}

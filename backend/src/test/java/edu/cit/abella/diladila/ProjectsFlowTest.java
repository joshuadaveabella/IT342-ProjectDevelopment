package edu.cit.abella.diladila;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Increment 3: projects, roles per project, task board, discussion, decision log, dashboard. */
@SpringBootTest
@AutoConfigureMockMvc
class ProjectsFlowTest {

    private static final String PW = "Passw0rdOK";

    @Autowired MockMvc mvc;

    // ---------------- helpers ----------------

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"User " + email + "\",\"email\":\"" + email + "\",\"password\":\"" + PW + "\"}"))
                .andExpect(status().isCreated());
    }

    private MockHttpSession login(String email) throws Exception {
        MvcResult res = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PW + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    /** Registers the account and signs it in. */
    private MockHttpSession user(String email) throws Exception {
        register(email);
        return login(email);
    }

    private long idOf(MvcResult r, String path) throws Exception {
        Number n = JsonPath.read(r.getResponse().getContentAsString(), path);
        return n.longValue();
    }

    private long userId(MockHttpSession s) throws Exception {
        return idOf(mvc.perform(get("/api/auth/me").session(s)).andExpect(status().isOk()).andReturn(), "$.id");
    }

    private long createProject(MockHttpSession s, String name) throws Exception {
        return idOf(mvc.perform(post("/api/projects").session(s).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"description\":\"d\"}"))
                .andExpect(status().isCreated()).andReturn(), "$.id");
    }

    private void invite(MockHttpSession lead, long pid, String email) throws Exception {
        mvc.perform(post("/api/projects/" + pid + "/invitations").session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk());
    }

    private String taskJson(String title, long ownerId, String due) {
        return "{\"title\":\"" + title + "\",\"ownerId\":" + ownerId
                + (due == null ? "" : ",\"dueDate\":\"" + due + "\"") + "}";
    }

    private long createTask(MockHttpSession lead, long pid, String title, long ownerId, String due) throws Exception {
        return idOf(mvc.perform(post("/api/projects/" + pid + "/tasks").session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(taskJson(title, ownerId, due)))
                .andExpect(status().isCreated()).andReturn(), "$.id");
    }

    private void setStatus(MockHttpSession s, long pid, long tid, String st, int expected) throws Exception {
        mvc.perform(patch("/api/projects/" + pid + "/tasks/" + tid + "/status").session(s).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + st + "\"}"))
                .andExpect(status().is(expected));
    }

    // ---------------- projects and the board ----------------

    @Test
    void creatorBecomesLeadAndCanRunTheBoard() throws Exception {
        MockHttpSession lead = user("p1lead@example.com");
        long me = userId(lead);
        long pid = createProject(lead, "Capstone");

        mvc.perform(get("/api/projects/" + pid).session(lead)).andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("LEAD"))
                .andExpect(jsonPath("$.members.length()").value(1));
        mvc.perform(get("/api/projects").session(lead)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Capstone"));

        long tid = createTask(lead, pid, "Write SRS", me, LocalDate.now().plusDays(5).toString());
        mvc.perform(get("/api/projects/" + pid + "/tasks").session(lead)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("TO_DO"))
                .andExpect(jsonPath("$[0].overdue").value(false));

        setStatus(lead, pid, tid, "IN_PROGRESS", 200);
        mvc.perform(get("/api/projects/" + pid + "/tasks/" + tid).session(lead)).andExpect(status().isOk())
                .andExpect(jsonPath("$.history.length()").value(2));

        // filters
        mvc.perform(get("/api/projects/" + pid + "/tasks?status=DONE").session(lead)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/projects/" + pid + "/tasks?q=srs").session(lead)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void projectInputIsValidated() throws Exception {
        MockHttpSession u = user("p2user@example.com");
        mvc.perform(post("/api/projects").session(u).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"  \"}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").exists());
        mvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
    }

    @Test
    void nonMembersAreRejectedEverywhere() throws Exception {
        MockHttpSession lead = user("p3lead@example.com");
        MockHttpSession stranger = user("p3stranger@example.com");
        long pid = createProject(lead, "Private");
        long tid = createTask(lead, pid, "Secret", userId(lead), null);

        mvc.perform(get("/api/projects/" + pid).session(stranger)).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + pid + "/tasks").session(stranger)).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + pid + "/tasks/" + tid + "/comments").session(stranger)).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + pid + "/dashboard").session(stranger)).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + pid + "/decisions").session(stranger)).andExpect(status().isForbidden());
        mvc.perform(post("/api/projects/" + pid + "/tasks").session(stranger).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(taskJson("x", userId(stranger), null)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/projects").session(stranger)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void membersCannotUseLeadOnlyOperationsAndOnlyOwnersChangeStatus() throws Exception {
        MockHttpSession lead = user("p4lead@example.com");
        MockHttpSession member = user("p4member@example.com");
        long leadId = userId(lead);
        long memberId = userId(member);
        long pid = createProject(lead, "Roles");
        invite(lead, pid, "p4member@example.com");

        mvc.perform(get("/api/projects/" + pid).session(member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("MEMBER"));

        // lead-only: create task, invite, edit project, archive
        mvc.perform(post("/api/projects/" + pid + "/tasks").session(member).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(taskJson("nope", memberId, null)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/projects/" + pid + "/invitations").session(member).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"x@example.com\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/projects/" + pid + "/archive").session(member).with(csrf()))
                .andExpect(status().isForbidden());

        long leadsTask = createTask(lead, pid, "Lead's task", leadId, null);
        long membersTask = createTask(lead, pid, "Member's task", memberId, null);
        setStatus(member, pid, leadsTask, "DONE", 403);
        setStatus(member, pid, membersTask, "DONE", 200);
        setStatus(lead, pid, membersTask, "TO_DO", 200); // a lead may change any task

        mvc.perform(delete("/api/projects/" + pid + "/tasks/" + membersTask).session(member).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void everyTaskNeedsAnOwnerWhoIsAMember() throws Exception {
        MockHttpSession lead = user("p5lead@example.com");
        MockHttpSession outsider = user("p5outsider@example.com");
        long pid = createProject(lead, "Owners");

        mvc.perform(post("/api/projects/" + pid + "/tasks").session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"No owner\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields.ownerId").exists());
        mvc.perform(post("/api/projects/" + pid + "/tasks").session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(taskJson("Outsider owner", userId(outsider), null)))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/projects/" + pid + "/tasks").session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(taskJson("", userId(lead), null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.title").exists());
    }

    @Test
    void leadCanReassignEditAndDeleteTasks() throws Exception {
        MockHttpSession lead = user("p6lead@example.com");
        MockHttpSession member = user("p6member@example.com");
        long pid = createProject(lead, "Reassign");
        invite(lead, pid, "p6member@example.com");
        long tid = createTask(lead, pid, "Move me", userId(lead), null);

        mvc.perform(put("/api/projects/" + pid + "/tasks/" + tid).session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Moved\",\"ownerId\":" + userId(member) + ",\"priority\":\"HIGH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Moved"))
                .andExpect(jsonPath("$.ownerName").value("User p6member@example.com"))
                .andExpect(jsonPath("$.priority").value("HIGH"));

        mvc.perform(delete("/api/projects/" + pid + "/tasks/" + tid).session(lead).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/projects/" + pid + "/tasks/" + tid).session(lead)).andExpect(status().isNotFound());
    }

    // ---------------- invitations and members ----------------

    @Test
    void invitationForAnEmailWithoutAnAccountIsAppliedAtRegistration() throws Exception {
        MockHttpSession lead = user("p7lead@example.com");
        long pid = createProject(lead, "Invites");
        mvc.perform(post("/api/projects/" + pid + "/invitations").session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"Later@Example.com\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));

        MockHttpSession later = user("later@example.com");
        mvc.perform(get("/api/projects").session(later)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Invites"))
                .andExpect(jsonPath("$[0].myRole").value("MEMBER"));
    }

    @Test
    void aProjectAlwaysKeepsOneLeadAndMembersWithTasksStay() throws Exception {
        MockHttpSession lead = user("p8lead@example.com");
        MockHttpSession member = user("p8member@example.com");
        long pid = createProject(lead, "Last lead");
        invite(lead, pid, "p8member@example.com");
        long leadId = userId(lead);
        long memberId = userId(member);

        mvc.perform(put("/api/projects/" + pid + "/members/" + leadId).session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MEMBER\"}"))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/projects/" + pid + "/members/" + leadId).session(lead).with(csrf()))
                .andExpect(status().isConflict());

        createTask(lead, pid, "Owned", memberId, null);
        mvc.perform(delete("/api/projects/" + pid + "/members/" + memberId).session(lead).with(csrf()))
                .andExpect(status().isConflict());

        // promote the member, then the original lead may step down
        mvc.perform(put("/api/projects/" + pid + "/members/" + memberId).session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"LEAD\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("LEAD"));
        mvc.perform(put("/api/projects/" + pid + "/members/" + leadId).session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MEMBER\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void archivedProjectsAreReadOnly() throws Exception {
        MockHttpSession lead = user("p9lead@example.com");
        long pid = createProject(lead, "Old");
        long tid = createTask(lead, pid, "Before archive", userId(lead), null);

        mvc.perform(post("/api/projects/" + pid + "/archive").session(lead).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(true));

        mvc.perform(post("/api/projects/" + pid + "/tasks").session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(taskJson("late", userId(lead), null)))
                .andExpect(status().isConflict());
        setStatus(lead, pid, tid, "DONE", 409);
        mvc.perform(get("/api/projects/" + pid + "/tasks").session(lead)).andExpect(status().isOk());
    }

    // ---------------- discussion and decisions ----------------

    @Test
    void membersDiscussTasksAndLogDecisions() throws Exception {
        MockHttpSession lead = user("p10lead@example.com");
        MockHttpSession member = user("p10member@example.com");
        MockHttpSession other = user("p10other@example.com");
        long pid = createProject(lead, "Talk");
        invite(lead, pid, "p10member@example.com");
        invite(lead, pid, "p10other@example.com");
        long tid = createTask(lead, pid, "Choose database", userId(lead), null);
        String base = "/api/projects/" + pid + "/tasks/" + tid + "/comments";

        MvcResult posted = mvc.perform(post(base).session(member).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"Let us use PostgreSQL\"}")).andExpect(status().isCreated()).andReturn();
        long cid = idOf(posted, "$.id");
        mvc.perform(post(base).session(member).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"   \"}")).andExpect(status().isBadRequest());

        mvc.perform(get(base).session(lead)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].body").value("Let us use PostgreSQL"))
                .andExpect(jsonPath("$[0].canDelete").value(true)); // lead may delete any comment

        // another member cannot edit, delete or mark the comment
        mvc.perform(put(base + "/" + cid).session(other).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"hijack\"}")).andExpect(status().isForbidden());
        mvc.perform(delete(base + "/" + cid).session(other).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(put(base + "/" + cid + "/decision").session(other).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":true}")).andExpect(status().isForbidden());

        // the author edits (gets an edited marker) and marks the decision
        mvc.perform(put(base + "/" + cid).session(member).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"Decision: use PostgreSQL\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.editedAt").exists());
        mvc.perform(put(base + "/" + cid + "/decision").session(member).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.decision").value(true));

        mvc.perform(get("/api/projects/" + pid + "/decisions").session(other)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].taskTitle").value("Choose database"));
        mvc.perform(get("/api/projects/" + pid + "/decisions?q=postgres").session(other))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/projects/" + pid + "/decisions?q=mongodb").session(other))
                .andExpect(jsonPath("$.length()").value(0));

        // reversing the marking removes it from the log; a lead can delete the comment
        mvc.perform(put(base + "/" + cid + "/decision").session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":false}")).andExpect(status().isOk());
        mvc.perform(get("/api/projects/" + pid + "/decisions").session(lead)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete(base + "/" + cid).session(lead).with(csrf())).andExpect(status().isNoContent());
    }

    // ---------------- dashboard ----------------

    @Test
    void dashboardCountsStatusOverdueAndWorkload() throws Exception {
        MockHttpSession lead = user("p11lead@example.com");
        MockHttpSession member = user("p11member@example.com");
        long pid = createProject(lead, "Numbers");
        invite(lead, pid, "p11member@example.com");
        long leadId = userId(lead);

        createTask(lead, pid, "Late one", leadId, LocalDate.now().minusDays(3).toString());
        long done = createTask(lead, pid, "Finished", userId(member), null);
        createTask(lead, pid, "Plain", leadId, null);
        setStatus(lead, pid, done, "DONE", 200);

        mvc.perform(get("/api/projects/" + pid + "/dashboard").session(member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.byStatus.DONE").value(1))
                .andExpect(jsonPath("$.byStatus.TO_DO").value(2))
                .andExpect(jsonPath("$.completionRate").value(33.3))
                .andExpect(jsonPath("$.overdue.length()").value(1))
                .andExpect(jsonPath("$.overdue[0].daysOverdue").value(3))
                .andExpect(jsonPath("$.members.length()").value(2));

        MvcResult csv = mvc.perform(get("/api/projects/" + pid + "/dashboard.csv").session(lead))
                .andExpect(status().isOk()).andReturn();
        assertTrue(csv.getResponse().getContentAsString().contains("Late one"));
        mvc.perform(get("/api/projects/" + pid + "/dashboard.csv").session(member)).andExpect(status().isForbidden());
    }
}

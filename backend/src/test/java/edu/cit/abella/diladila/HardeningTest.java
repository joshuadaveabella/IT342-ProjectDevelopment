package edu.cit.abella.diladila;

import com.jayway.jsonpath.JsonPath;
import edu.cit.abella.diladila.google.GoogleIdentity;
import edu.cit.abella.diladila.google.GoogleTokenVerifier;
import edu.cit.abella.diladila.google.InvalidGoogleTokenException;
import edu.cit.abella.diladila.web.ServiceUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Hardening activity: valid request, invalid request (400), unauthenticated (401), another user's record (403/404),
 * external system failure (Google down), plus the fixes for ISS-02 to ISS-05 and error-response safety.
 * Google is replaced by a mock so no network is used.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HardeningTest {

    private static final String PW = "Passw0rdOK";

    @Autowired MockMvc mvc;
    @MockBean GoogleTokenVerifier google;
    @MockBean JavaMailSender mail;

    // ---------------- helpers ----------------

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"User " + email + "\",\"email\":\"" + email + "\",\"password\":\"" + PW + "\"}"))
                .andExpect(status().isCreated());
    }

    private MockHttpSession login(String email, String pw) throws Exception {
        MvcResult res = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + pw + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    private MockHttpSession user(String email) throws Exception {
        register(email);
        return login(email, PW);
    }

    private long createProject(MockHttpSession s, String name) throws Exception {
        MvcResult r = mvc.perform(post("/api/projects").session(s).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"description\":\"d\"}"))
                .andExpect(status().isCreated()).andReturn();
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private long userId(MockHttpSession s) throws Exception {
        MvcResult r = mvc.perform(get("/api/auth/me").session(s)).andExpect(status().isOk()).andReturn();
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private void googleLogin(String credential, int expected) throws Exception {
        mvc.perform(post("/api/auth/google").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"credential\":\"" + credential + "\"}")).andExpect(status().is(expected));
    }

    // ---------------- 1. valid request ----------------

    @Test
    void validGoogleSignInCreatesAMemberAccountAndSession() throws Exception {
        when(google.verify("good-token")).thenReturn(new GoogleIdentity("g.valid@example.com", "Gina Google", null));

        MvcResult res = mvc.perform(post("/api/auth/google").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"credential\":\"good-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("g.valid@example.com"))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();
        MockHttpSession s = (MockHttpSession) res.getRequest().getSession(false);

        mvc.perform(get("/api/auth/me").session(s)).andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Gina Google"));
        // signing in again finds the same account instead of creating a second one
        googleLogin("good-token", 200);
    }

    // ---------------- 2. invalid request (400) ----------------

    @Test
    void invalidRequestsReturn400WithFieldErrors() throws Exception {
        MockHttpSession s = user("h400@example.com");
        mvc.perform(post("/api/projects").session(s).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"   \",\"description\":\"d\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").exists());
        mvc.perform(post("/api/auth/google").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"credential\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.credential").exists());
        // wrong type in a query parameter is a 400, not a 500
        long pid = createProject(s, "Typed");
        mvc.perform(get("/api/projects/" + pid + "/tasks?status=NOT_A_STATUS").session(s))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid request parameter."));
    }

    // ---------------- 3. unauthenticated (401) ----------------

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mvc.perform(get("/api/projects")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/lead/users")).andExpect(status().isUnauthorized());
    }

    // ---------------- 4. another user's record (403 / 404) ----------------

    @Test
    void anotherUsersProjectIsForbiddenAndForeignIdsAreNotFound() throws Exception {
        MockHttpSession owner = user("h.owner@example.com");
        MockHttpSession stranger = user("h.stranger@example.com");
        long pid = createProject(owner, "Private");
        long other = createProject(stranger, "Elsewhere");

        mvc.perform(get("/api/projects/" + pid).session(stranger)).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + pid + "/tasks").session(stranger)).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + pid + "/dashboard").session(stranger)).andExpect(status().isForbidden());
        // a task id from another project cannot be reached through your own project's URL
        mvc.perform(get("/api/projects/" + other + "/tasks/999999").session(stranger)).andExpect(status().isNotFound());
        // the list only contains your own projects
        mvc.perform(get("/api/projects").session(stranger)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Elsewhere"));
    }

    @Test
    void roleChecksAreEnforcedInTheBackend() throws Exception {
        MockHttpSession member = user("h.member@example.com"); // default account role is MEMBER
        mvc.perform(get("/api/lead/dashboard").session(member)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mvc.perform(get("/api/lead/users").session(member)).andExpect(status().isForbidden());
    }

    // ---------------- 5. external system failure ----------------

    @Test
    void googleDownReturns503AndPasswordSignInStillWorks() throws Exception {
        when(google.verify(anyString())).thenThrow(new ServiceUnavailableException("Google sign-in is not responding."));
        register("h.fallback@example.com");

        mvc.perform(post("/api/auth/google").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"credential\":\"any\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("Google sign-in is not responding."));

        // fallback: the app is still up and normal sign-in works
        MockHttpSession s = login("h.fallback@example.com", PW);
        mvc.perform(get("/api/auth/me").session(s)).andExpect(status().isOk());
    }

    @Test
    void emailServerDownDoesNotBreakForgotPassword() throws Exception {
        register("h.mail@example.com");
        doThrow(new MailSendException("SMTP server is down")).when(mail).send(any(SimpleMailMessage.class));

        // the send fails, the error is logged, and the user still gets the same generic answer (no crash, no leak)
        mvc.perform(post("/api/auth/forgot-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"h.mail@example.com\"}"))
                .andExpect(status().isAccepted());
        verify(mail).send(any(SimpleMailMessage.class));
    }

    @Test
    void rejectedGoogleTokenReturns401() throws Exception {
        when(google.verify("forged")).thenThrow(new InvalidGoogleTokenException("Google sign-in could not be verified. Please try again."));
        googleLogin("forged", 401);
    }

    @Test
    void googleConfigEndpointNeverReturnsASecret() throws Exception {
        when(google.isConfigured()).thenReturn(true);
        when(google.clientId()).thenReturn("1234.apps.googleusercontent.com");
        mvc.perform(get("/api/auth/config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.googleEnabled").value(true))
                .andExpect(jsonPath("$.googleClientId").value("1234.apps.googleusercontent.com"))
                .andExpect(jsonPath("$.clientSecret").doesNotExist());
    }

    // ---------------- ISS-02: sessions end after a password change ----------------

    @Test
    void otherSessionsEndWhenThePasswordChanges() throws Exception {
        register("h.sessions@example.com");
        MockHttpSession a = login("h.sessions@example.com", PW);
        MockHttpSession b = login("h.sessions@example.com", PW);
        mvc.perform(get("/api/auth/me").session(b)).andExpect(status().isOk());

        Thread.sleep(20);
        mvc.perform(post("/api/account/change-password").session(a).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + PW + "\",\"newPassword\":\"NewPassw0rd1\",\"confirmPassword\":\"NewPassw0rd1\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/auth/me").session(b)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").session(a)).andExpect(status().isOk()); // the session that made the change stays
    }

    // ---------------- ISS-03: limit failed sign-ins ----------------

    @Test
    void tooManyFailedSignInsReturn429() throws Exception {
        register("h.locked@example.com");
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"h.locked@example.com\",\"password\":\"wrong-" + i + "\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"h.locked@example.com\",\"password\":\"" + PW + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429));
    }

    // ---------------- ISS-05: reopen a project, cancel an invitation ----------------

    @Test
    void leadCanRestoreAnArchivedProjectAndCancelAnInvitation() throws Exception {
        MockHttpSession lead = user("h.lifecycle@example.com");
        long pid = createProject(lead, "Lifecycle");

        MvcResult inv = mvc.perform(post("/api/projects/" + pid + "/invitations").session(lead).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"nobody.yet@example.com\"}"))
                .andExpect(status().isOk()).andReturn();
        MvcResult detail = mvc.perform(get("/api/projects/" + pid).session(lead))
                .andExpect(jsonPath("$.invitations.length()").value(1)).andReturn();
        long invId = ((Number) JsonPath.read(detail.getResponse().getContentAsString(), "$.invitations[0].id")).longValue();
        mvc.perform(delete("/api/projects/" + pid + "/invitations/" + invId).session(lead).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/projects/" + pid).session(lead)).andExpect(jsonPath("$.invitations.length()").value(0));
        assertTrue(inv.getResponse().getContentAsString().contains("PENDING"));

        mvc.perform(post("/api/projects/" + pid + "/archive").session(lead).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(true));
        mvc.perform(post("/api/projects/" + pid + "/restore").session(lead).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(false));
    }

    // ---------------- pagination ----------------

    @Test
    void listEndpointsArePaginated() throws Exception {
        MockHttpSession s = user("h.paging@example.com");
        createProject(s, "P1");
        createProject(s, "P2");
        createProject(s, "P3");

        mvc.perform(get("/api/projects?page=0&size=2").session(s)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(header().string("X-Total-Count", "3"))
                .andExpect(header().string("X-Page-Size", "2"));
        mvc.perform(get("/api/projects?page=1&size=2").session(s)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/projects?size=0").session(s)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/projects?page=-1").session(s)).andExpect(status().isBadRequest());
    }

    // ---------------- safe error responses ----------------

    @Test
    void unknownRoutesAndWrongMethodsReturnJsonNotStackTraces() throws Exception {
        MockHttpSession s = user("h.errors@example.com");
        String notFound = mvc.perform(get("/api/does-not-exist").session(s))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404))
                .andReturn().getResponse().getContentAsString();
        String wrongMethod = mvc.perform(delete("/api/projects").session(s).with(csrf()))
                .andExpect(status().isMethodNotAllowed()).andExpect(jsonPath("$.status").value(405))
                .andReturn().getResponse().getContentAsString();
        for (String body : new String[] {notFound, wrongMethod}) {
            assertFalse(body.contains("Exception"), body);
            assertFalse(body.contains("at edu.cit"), body);
        }
    }

    @Test
    void responsesNeverContainPasswordHashes() throws Exception {
        MockHttpSession lead = user("h.nohash@example.com");
        long pid = createProject(lead, "Hashes");
        String me = mvc.perform(get("/api/auth/me").session(lead)).andReturn().getResponse().getContentAsString();
        String project = mvc.perform(get("/api/projects/" + pid).session(lead)).andReturn().getResponse().getContentAsString();
        String profile = mvc.perform(get("/api/profile").session(lead)).andReturn().getResponse().getContentAsString();
        for (String body : new String[] {me, project, profile}) {
            assertFalse(body.toLowerCase().contains("passwordhash"), body);
            assertFalse(body.contains("$2a$"), body);
        }
        assertTrue(userId(lead) > 0);
    }
}

package edu.cit.abella.diladila.google;

import edu.cit.abella.diladila.auth.AuthService;
import edu.cit.abella.diladila.auth.SessionSigner;
import edu.cit.abella.diladila.auth.dto.UserResponse;
import edu.cit.abella.diladila.user.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/** Google sign-in endpoints (SRS FR-001, FR-002). Local email/password sign-in is unchanged. */
@RestController
@RequestMapping("/api/auth")
public class GoogleAuthController {

    public record GoogleLoginRequest(
            @NotBlank(message = "Google credential is required")
            @Size(max = 4096, message = "Google credential is too long")
            String credential) {
    }

    private final GoogleTokenVerifier verifier;
    private final AuthService authService;
    private final SessionSigner signer;

    public GoogleAuthController(GoogleTokenVerifier verifier, AuthService authService, SessionSigner signer) {
        this.verifier = verifier;
        this.authService = authService;
        this.signer = signer;
    }

    /** Tells the SPA whether to show the Google button. The client id is public; no secret is returned. */
    @GetMapping("/config")
    public Map<String, Object> config() {
        Map<String, Object> m = new HashMap<>();
        m.put("googleEnabled", verifier.isConfigured());
        m.put("googleClientId", verifier.isConfigured() ? verifier.clientId() : null);
        return m;
    }

    @PostMapping("/google")
    public UserResponse google(@Valid @RequestBody GoogleLoginRequest req,
                               HttpServletRequest request, HttpServletResponse response) {
        GoogleIdentity identity = verifier.verify(req.credential());
        AppUser user = authService.findOrCreateGoogleUser(identity);
        signer.signIn(user, request, response);
        return UserResponse.from(user);
    }
}

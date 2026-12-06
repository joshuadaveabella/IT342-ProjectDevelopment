package edu.cit.abella.diladila.auth;

import edu.cit.abella.diladila.config.SessionFreshnessFilter;
import edu.cit.abella.diladila.user.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/** Opens a server-side session for an account that was verified by another method (Google). */
@Component
public class SessionSigner {

    private final UserDetailsService details;
    private final SecurityContextRepository contextRepo;

    public SessionSigner(UserDetailsService details, SecurityContextRepository contextRepo) {
        this.details = details;
        this.contextRepo = contextRepo;
    }

    public void signIn(AppUser user, HttpServletRequest request, HttpServletResponse response) {
        UserDetails ud = details.loadUserByUsername(user.getEmail());
        if (!ud.isEnabled()) {
            throw new DisabledException("disabled");
        }
        if (request.getSession(false) != null) {
            request.changeSessionId(); // session fixation protection
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(ud, null, ud.getAuthorities()));
        SecurityContextHolder.setContext(context);
        contextRepo.saveContext(context, request, response);
        SessionFreshnessFilter.stamp(request);
    }
}

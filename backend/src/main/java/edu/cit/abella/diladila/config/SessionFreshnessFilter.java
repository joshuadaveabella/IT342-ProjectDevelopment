package edu.cit.abella.diladila.config;

import edu.cit.abella.diladila.user.AppUser;
import edu.cit.abella.diladila.user.AppUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Ends sessions that were opened before the account's password last changed (ISS-02), and sessions of
 * accounts that were deleted or disabled. The sign-in time is stored in the session when the user signs in.
 * The request then continues unauthenticated, so the API answers 401 and React sends the user to the login page.
 */
public class SessionFreshnessFilter extends OncePerRequestFilter {

    public static final String SIGNED_IN_AT = "diladila.signedInAt";

    private final AppUserRepository users;

    public SessionFreshnessFilter(AppUserRepository users) {
        this.users = users;
    }

    /** Call after a successful sign-in, and after a password change in the session that made the change. */
    public static void stamp(HttpServletRequest request) {
        request.getSession(true).setAttribute(SIGNED_IN_AT, System.currentTimeMillis());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        HttpSession session = req.getSession(false);
        if (session != null && auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            Object stamp = session.getAttribute(SIGNED_IN_AT);
            Optional<AppUser> user = users.findByEmailIgnoreCase(auth.getName());
            boolean stale = user.isEmpty() || !user.get().isEnabled()
                    || (stamp instanceof Long signedIn && user.get().getPasswordChangedAt() != null
                        && signedIn < user.get().getPasswordChangedAt().toEpochMilli());
            if (stale) {
                SecurityContextHolder.clearContext();
                session.invalidate();
            }
        }
        chain.doFilter(req, res);
    }
}

package edu.cit.abella.diladila.auth;

import edu.cit.abella.diladila.auth.dto.RegisterRequest;
import edu.cit.abella.diladila.google.GoogleIdentity;
import edu.cit.abella.diladila.project.ProjectService;
import edu.cit.abella.diladila.user.AppUser;
import edu.cit.abella.diladila.user.AppUserRepository;
import edu.cit.abella.diladila.user.Role;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.HexFormat;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final ProjectService projectService;

    public AuthService(AppUserRepository users, PasswordEncoder encoder, ProjectService projectService) {
        this.users = users;
        this.encoder = encoder;
        this.projectService = projectService;
    }

    @Transactional
    public AppUser register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException();
        }
        Role role = req.role() == null ? Role.MEMBER : req.role();
        AppUser user = new AppUser(req.fullName().trim(), email, encoder.encode(req.password()), role);
        AppUser saved;
        try {
            saved = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException race) {
            // two simultaneous sign-ups: the unique constraint is the final guard
            throw new DuplicateEmailException();
        }
        // projects that invited this email before it had an account (SRS FR-008)
        projectService.applyInvitations(saved);
        return saved;
    }

    /**
     * Google sign-in: use the existing account with that verified email, or create a MEMBER account.
     * A Google-created account gets a random BCrypt password nobody knows; the person can set one with "Forgot password".
     */
    @Transactional
    public AppUser findOrCreateGoogleUser(GoogleIdentity identity) {
        String email = identity.email().trim().toLowerCase();
        return users.findByEmailIgnoreCase(email).orElseGet(() -> {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            String name = identity.name().trim();
            AppUser user = new AppUser(name.length() > 100 ? name.substring(0, 100) : name, email,
                    encoder.encode(HexFormat.of().formatHex(random)), Role.MEMBER);
            if (identity.pictureUrl() != null) {
                user.updateProfile(user.getFullName(), null, null, identity.pictureUrl());
            }
            // a simultaneous duplicate surfaces as DataIntegrityViolationException -> HTTP 409, the retry succeeds
            AppUser saved = users.saveAndFlush(user);
            projectService.applyInvitations(saved);
            return saved;
        });
    }

    public AppUser getByEmail(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow();
    }
}

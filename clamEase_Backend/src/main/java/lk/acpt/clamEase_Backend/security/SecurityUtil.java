package lk.acpt.clamEase_Backend.security;

import lk.acpt.clamEase_Backend.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public final class SecurityUtil {

    private SecurityUtil() {
    }

    /** The logged-in user, or empty for public requests and background jobs. */
    public static Optional<AuthenticatedUser> currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public static AuthenticatedUser requireUser() {
        return currentUser().orElseThrow(() -> new UnauthorizedException("Please log in to continue"));
    }
}

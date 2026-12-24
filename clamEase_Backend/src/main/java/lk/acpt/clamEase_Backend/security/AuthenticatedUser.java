package lk.acpt.clamEase_Backend.security;

import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** The logged-in user, as held in the security context. The username is the user id. */
public record AuthenticatedUser(Long id, Role role, boolean active, boolean mustChangePassword,
                                LocalDateTime sessionsValidFrom) implements UserDetails {

    public static AuthenticatedUser from(User user) {
        return new AuthenticatedUser(user.getId(), user.getRole(), user.getStatus() == UserStatus.ACTIVE,
                user.isMustChangePassword(), user.getSessionsValidFrom());
    }

    /** False for tokens from before the user's sessions were ended, e.g. by a password reset. */
    public boolean acceptsTokenIssuedAt(LocalDateTime issuedAt) {
        return sessionsValidFrom == null || !issuedAt.isBefore(sessionsValidFrom);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(role.authority()));
    }

    /** Not kept: requests are authenticated by JWT, not by password. */
    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return id.toString();
    }

    @Override
    public boolean isEnabled() {
        return active;
    }
}

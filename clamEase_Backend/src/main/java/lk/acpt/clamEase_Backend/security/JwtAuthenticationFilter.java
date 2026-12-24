package lk.acpt.clamEase_Backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Logs the user in for this request if it has a valid "Authorization: Bearer" token.
 * The user is read from the database each time, so deactivation and role changes apply at once.
 * Not a Spring bean on purpose: Boot would also register it outside the security chain.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final CustomUserDetailsService userDetailsService;
    private final Clock clock;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(PREFIX)) {
            jwtUtil.parse(header.substring(PREFIX.length())).ifPresent(this::authenticate);
        }
        chain.doFilter(request, response);
    }

    private void authenticate(JwtUtil.AccessToken token) {
        try {
            AuthenticatedUser user = userDetailsService.loadUserByUsername(token.userId().toString());
            LocalDateTime issuedAt = LocalDateTime.ofInstant(token.issuedAt(), clock.getZone());
            if (user.isEnabled() && user.acceptsTokenIssuedAt(issuedAt)) {
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
                SecurityContextHolder.setContext(context);
            }
        } catch (UsernameNotFoundException ex) {
            // The user was deleted: carry on as not logged in, which ends in a 401
        }
    }
}

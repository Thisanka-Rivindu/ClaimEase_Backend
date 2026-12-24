package lk.acpt.clamEase_Backend.config;

import jakarta.servlet.DispatcherType;
import lk.acpt.clamEase_Backend.security.AuthenticatedUser;
import lk.acpt.clamEase_Backend.security.CustomUserDetailsService;
import lk.acpt.clamEase_Backend.security.JwtAccessDeniedHandler;
import lk.acpt.clamEase_Backend.security.JwtAuthEntryPoint;
import lk.acpt.clamEase_Backend.security.JwtAuthenticationFilter;
import lk.acpt.clamEase_Backend.security.JwtUtil;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.time.Clock;
import java.util.function.Supplier;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** Logout is public because the refresh token in its body is the proof of identity. */
    private static final String[] PUBLIC_URLS = {
            "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout"};

    private static final String CHANGE_PASSWORD_URL = "/api/v1/account/change-password";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtUtil jwtUtil,
                                                   CustomUserDetailsService userDetailsService, Clock clock,
                                                   JwtAuthEntryPoint authEntryPoint,
                                                   JwtAccessDeniedHandler accessDeniedHandler) throws Exception {
        return http
                .cors(Customizer.withDefaults())
                // No cookies are used for login, so there is nothing for CSRF to abuse
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(PUBLIC_URLS).permitAll()
                        .requestMatchers(CHANGE_PASSWORD_URL).authenticated()
                        .anyRequest().access(SecurityConfig::hasOwnPassword))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(authEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(new JwtAuthenticationFilter(jwtUtil, userDetailsService, clock),
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /** Logged in, and not still using a temporary password. */
    private static AuthorizationDecision hasOwnPassword(Supplier<? extends Authentication> authentication,
                                                        RequestAuthorizationContext context) {
        return new AuthorizationDecision(authentication.get().getPrincipal() instanceof AuthenticatedUser user
                && !user.mustChangePassword());
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

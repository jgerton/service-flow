package com.jon.serviceflow.auth.config;

import com.jon.serviceflow.auth.application.ActiveUserService;
import com.jon.serviceflow.auth.application.AuthenticationFailedException;
import com.jon.serviceflow.auth.application.JwtService;
import com.jon.serviceflow.auth.application.ServiceFlowPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService tokens;
    private final ActiveUserService activeUsers;
    private final SecurityExceptionHandler failures;

    public JwtAuthenticationFilter(
            JwtService tokens,
            ActiveUserService activeUsers,
            SecurityExceptionHandler failures) {
        this.tokens = tokens;
        this.activeUsers = activeUsers;
        this.failures = failures;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization == null) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!authorization.startsWith(BEARER_PREFIX)
                || authorization.length() == BEARER_PREFIX.length()) {
            failures.commence(request, response, null);
            return;
        }

        try {
            ServiceFlowPrincipal principal = activeUsers.requireCurrent(
                    tokens.verify(authorization.substring(BEARER_PREFIX.length())));
            var authentication = new UsernamePasswordAuthenticationToken(
                    principal,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + principal.role().name())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
        } catch (AuthenticationFailedException exception) {
            SecurityContextHolder.clearContext();
            failures.commence(request, response, null);
        }
    }
}

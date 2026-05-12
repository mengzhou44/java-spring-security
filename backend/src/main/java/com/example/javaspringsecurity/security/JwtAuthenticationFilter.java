package com.example.javaspringsecurity.security;

import java.io.IOException;
import java.util.Collections;

import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import com.example.javaspringsecurity.config.JwtProperties;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * For {@code /api/**} (except {@code /api/public/**}), clears any session-based auth and authenticates only from the
 * HttpOnly JWT cookie so the {@link org.springframework.security.core.context.SecurityContext} reflects the JWT
 * principal.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    public JwtAuthenticationFilter(JwtService jwtService, JwtProperties jwtProperties) {
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (!requiresJwtPath(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        SecurityContextHolder.clearContext();

        String token = resolveTokenFromCookie(request);
        if (StringUtils.hasText(token)) {
            try {
                AppUserPrincipal principal = jwtService.parseAndValidate(token);
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        principal, null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
                System.out.println(
                        "[AUTH FLOW 5/5] JWT OK — " + request.getMethod() + " " + request.getRequestURI()
                                + " email=" + principal.getEmail());
            } catch (JwtException ignored) {
                System.out.println(
                        "[AUTH FLOW 5/5] JWT missing/invalid — " + request.getMethod() + " "
                                + request.getRequestURI());
                // leave context cleared → 401 for protected API
            }
        }

        filterChain.doFilter(request, response);
    }

    private static boolean requiresJwtPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/api/") && !uri.startsWith("/api/public/");
    }

    private String resolveTokenFromCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie c : request.getCookies()) {
            if (jwtProperties.getCookieName().equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}

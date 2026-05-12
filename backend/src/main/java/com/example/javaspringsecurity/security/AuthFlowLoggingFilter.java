package com.example.javaspringsecurity.security;

import java.io.IOException;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Demo-only: print auth steps to the terminal where Spring Boot runs. */
@Component
public class AuthFlowLoggingFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (uri.startsWith("/oauth2/authorization/")) {
            String registrationId = uri.length() > "/oauth2/authorization/".length()
                    ? uri.substring("/oauth2/authorization/".length())
                    : "?";
            System.out.println(
                    "[AUTH FLOW 2/5] Browser hit " + uri
                            + " — Spring will redirect to Google (registrationId=" + registrationId + ")");
        } else if (uri.startsWith("/login/oauth2/code/")) {
            boolean hasCode = request.getParameter("code") != null;
            boolean hasState = request.getParameter("state") != null;
            System.out.println(
                    "[AUTH FLOW 3/5] OAuth callback — path=" + uri + " code?=" + hasCode + " state?=" + hasState
                            + " (server exchanges code for tokens next)");
        }
        filterChain.doFilter(request, response);
    }
}

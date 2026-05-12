package com.example.javaspringsecurity.config;

import java.io.IOException;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import com.example.javaspringsecurity.security.JwtService;
import com.example.javaspringsecurity.web.OAuthRedirectController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    public OAuth2LoginSuccessHandler(JwtService jwtService, JwtProperties jwtProperties) {
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException {
        OAuth2User user = (OAuth2User) authentication.getPrincipal();
        String jwt = jwtService.createAccessToken(user);
        System.out.println(
                "[AUTH FLOW 4/5] OAuth2 OK — name=" + user.getName() + " email=" + user.getAttribute("email")
                        + " → Set-Cookie JWT (" + jwtProperties.getCookieName() + ")");

        ResponseCookie cookie = ResponseCookie.from(jwtProperties.getCookieName(), jwt)
                .httpOnly(true)
                .secure(jwtProperties.isCookieSecure())
                .path("/")
                .maxAge(Duration.ofMillis(jwtProperties.getExpirationMs()))
                .sameSite("Strict")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        String returnPath = "/";
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object raw = session.getAttribute(OAuthRedirectController.SESSION_RETURN_PATH);
            if (raw instanceof String s && !s.isBlank()) {
                returnPath = OAuthRedirectController.sanitizeReturnPath(s);
            }
            session.removeAttribute(OAuthRedirectController.SESSION_RETURN_PATH);
        }
        String target = frontendUrl + returnPath;
        System.out.println("[AUTH FLOW 4/5] Redirect SPA → " + target);
        response.sendRedirect(target);
    }
}

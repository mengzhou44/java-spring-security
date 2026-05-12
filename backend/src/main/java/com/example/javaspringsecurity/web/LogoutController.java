package com.example.javaspringsecurity.web;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.javaspringsecurity.config.JwtProperties;

import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api")
public class LogoutController {

    private final JwtProperties jwtProperties;

    public LogoutController(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse response) {
        System.out.println("[AUTH FLOW] Logout — clear cookie " + jwtProperties.getCookieName());
        ResponseCookie cleared = ResponseCookie.from(jwtProperties.getCookieName(), "")
                .httpOnly(true)
                .secure(jwtProperties.isCookieSecure())
                .path("/")
                .maxAge(Duration.ZERO)
                .sameSite("Strict")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cleared.toString());
        return ResponseEntity.noContent().build();
    }
}

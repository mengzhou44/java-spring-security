package com.example.javaspringsecurity.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpSession;

@Controller
public class OAuthRedirectController {

    public static final String SESSION_RETURN_PATH = "OAUTH_LOGIN_RETURN_PATH";

    @GetMapping("/oauth/redirect")
    public String redirectToGoogle(
            @RequestParam(value = "to", defaultValue = "/") String to,
            HttpSession session) {
        String safe = sanitizeReturnPath(to);
        session.setAttribute(SESSION_RETURN_PATH, safe);
        System.out.println(
                "[AUTH FLOW 1/5] Login start — to=" + to + " storedReturn=" + safe + " sessionId=" + session.getId()
                        + " → redirect /oauth2/authorization/google");
        return "redirect:/oauth2/authorization/google";
    }

    /** Only allow same-origin frontend paths (open-redirect safe). */
    public static String sanitizeReturnPath(String to) {
        if (to == null) {
            return "/";
        }
        String path = to.split("\\?", 2)[0].split("#", 2)[0];
        if (!path.startsWith("/")) {
            return "/";
        }
        if (path.equals("/") || path.equals("/about") || path.equals("/users")) {
            return path;
        }
        return "/";
    }
}

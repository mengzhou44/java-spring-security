package com.example.javaspringsecurity.security;

import java.io.Serializable;

public class AppUserPrincipal implements Serializable {

    private final String subject;
    private final String email;
    private final String name;
    private final String picture;

    public AppUserPrincipal(String subject, String email, String name, String picture) {
        this.subject = subject;
        this.email = email;
        this.name = name;
        this.picture = picture;
    }

    public String getSubject() {
        return subject;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }

    public String getPicture() {
        return picture;
    }
}

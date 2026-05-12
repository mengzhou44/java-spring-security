package com.example.javaspringsecurity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.example.javaspringsecurity.config.JwtProperties;

@SpringBootApplication
@EnableConfigurationProperties(JwtProperties.class)
public class JavaSpringSecurityApplication {

    public static void main(String[] args) {
        SpringApplication.run(JavaSpringSecurityApplication.class, args);
    }
}

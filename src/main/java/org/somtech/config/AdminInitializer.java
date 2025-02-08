package org.somtech.config;

import org.somtech.security.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminInitializer implements CommandLineRunner {

    private final CustomUserDetailsService userDetailsService;

    @Autowired
    public AdminInitializer(CustomUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Override
    public void run(String... args) {
        // Create immutable super admin
        if (!userDetailsService.userExists("sysadmin")) {
            userDetailsService.saveUser("sysadmin", "superpassword", "ROLE_SYSADMIN");
        }
        // Create initial admin user if it doesn't exist.
        if (!userDetailsService.userExists("admin")) {
            userDetailsService.saveUser("admin", "password", "ROLE_ADMIN");
        }
    }
}
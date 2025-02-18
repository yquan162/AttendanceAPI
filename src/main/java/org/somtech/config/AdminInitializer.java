package org.somtech.config;

import org.somtech.model.entity.User;
import org.somtech.repository.UserRepository;
import org.somtech.security.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminInitializer implements CommandLineRunner {

    private final CustomUserDetailsService userDetailsService;

    @Value("${app.sysadmin.password}")
    private String SYSADMIN_PASSWORD;

    @Value("${app.admin.password}")
    private String ADMIN_PASSWORD;

    @Autowired
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    @Autowired
    public AdminInitializer(CustomUserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        // Handle sysadmin user
        if (!userDetailsService.userExists("sysadmin")) {
            userDetailsService.saveUser("sysadmin", SYSADMIN_PASSWORD, "ROLE_SYSADMIN");
        } else {
            userDetailsService.updatePassword("sysadmin", SYSADMIN_PASSWORD);
        }

        // Handle admin user
        if (!userDetailsService.userExists("admin")) {
            userDetailsService.saveUser("admin", ADMIN_PASSWORD, "ROLE_ADMIN");
        } else {
            userDetailsService.updatePassword("admin", ADMIN_PASSWORD);
        }
    }

}
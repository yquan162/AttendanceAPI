package org.somtech.config;

import org.somtech.model.entity.User;
import org.somtech.repository.UserRepository;
import org.somtech.service.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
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
        String sysadminEmail = "sysadmin@example.com";
        String adminEmail = "admin@example.com";

        // Handle sysadmin user
        if (!userDetailsService.userExists("sysadmin")) {
            userDetailsService.saveUser("sysadmin", SYSADMIN_PASSWORD, "ROLE_SYSADMIN", sysadminEmail);
        } else {
            User sysadmin = userRepository.findByUsername("sysadmin").orElseThrow();
            sysadmin.setEmail(sysadminEmail); // Ensure email is set correctly
            userRepository.save(sysadmin);
            userDetailsService.updatePassword("sysadmin", SYSADMIN_PASSWORD);
        }

        // Handle admin user
        if (!userDetailsService.userExists("admin")) {
            userDetailsService.saveUser("admin", ADMIN_PASSWORD, "ROLE_ADMIN", adminEmail);
        } else {
            User admin = userRepository.findByUsername("admin").orElseThrow();
            admin.setEmail(adminEmail); // Ensure email is set correctly
            userRepository.save(admin);
            userDetailsService.updatePassword("admin", ADMIN_PASSWORD);
        }


        // Handle test user
//        for(int i = 0; i < 25; i++) {
//            if (!userDetailsService.userExists("test" + i)) {
//                userDetailsService.saveUser("test" + i, "test" + i, "ROLE_USER", "test" + i+ "@test.test");
//            } else {
//                User test = userRepository.findByUsername("test" + i).orElseThrow();
//                test.setEmail("test" + i+ "@test.test"); // Ensure email is set correctly
//                userRepository.save(test);
//                userDetailsService.updatePassword("test" + i, "test" + i);
//            }
//        }
    }

}
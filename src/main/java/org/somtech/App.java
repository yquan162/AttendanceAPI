package org.somtech;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.ui.SetupWizard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

@SpringBootApplication
@EntityScan(basePackages = {"org.somtech.model", "org.somtech.config"})
@EnableCaching
@EnableScheduling
public class App implements ApplicationListener<ContextRefreshedEvent> {
    private static final Logger log = LoggerFactory.getLogger(App.class);

    @Value("${server.port:8080}")
    private int serverPort;

    public static void main(String[] args) {
        try {
            SetupWizard.runSetupIfNeeded();
            SpringApplication.run(App.class, args);
        } catch (IOException e) {
            log.error("Failed to initialize terminal UI: {}", e.getMessage());
            // Fallback to console input if terminal UI fails
            System.out.println("Terminal UI initialization failed. Please create application.properties manually.");
            System.exit(1);
        } catch (Exception e) {
            log.error("Failed to start application", e);
            System.exit(1);
        }
    }

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        try {
            // Load build-info.properties
            ClassPathResource resource = new ClassPathResource("build-info.properties");
            Properties buildProps = new Properties();
            try (InputStream input = resource.getInputStream()) {
                buildProps.load(input);
            }

            // Get build info with fallbacks
            String version = buildProps.getProperty("build.version", "development");
            String buildTime = buildProps.getProperty("build.time", "unknown");
            String gitCommit = buildProps.getProperty("git.commit", "unknown");
            String gitBranch = buildProps.getProperty("git.branch", "unknown");

            log.info("Application started on port: {}", serverPort);
            log.info("Version: {} (Build Time: {})", version, buildTime);
            log.info("Git Commit: {} (Branch: {})", gitCommit, gitBranch);
        } catch (IOException e) {
            log.warn("Could not load build information", e);
            log.info("Application started on port: {}", serverPort);
            log.info("Version: development (Build Time: unknown)");
        }
    }
}
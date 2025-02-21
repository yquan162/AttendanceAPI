package org.somtech;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.ui.SetupWizard;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;

import java.io.IOException;

@SpringBootApplication
@EntityScan(basePackages = {"org.somtech.model", "org.somtech.config"})
public class App implements ApplicationListener<ContextRefreshedEvent> {
    private static final Logger log = LoggerFactory.getLogger(App.class);

    @Value("${server.port:8080}")
    private int serverPort;

    @Value("${git.commit:unknown}")
    private String gitCommit;

    @Value("${git.commit.time:unknown}")
    private String gitCommitTime;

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
        log.info("Application started on port: {}", serverPort);
        log.info("Built from git commit: {} ({})", gitCommit, gitCommitTime);
    }

}
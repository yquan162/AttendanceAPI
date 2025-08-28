package org.somtech;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.ui.SetupWizard;
import org.somtech.ui.SetupWizardTextFallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

@SpringBootApplication
@EntityScan(basePackages = {"org.somtech.model", "org.somtech.config"})
@EnableCaching
@EnableScheduling
public class App implements ApplicationListener<ContextRefreshedEvent>, ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(App.class);

    @Value("${server.port:8080}")
    private int serverPort;

    @Autowired
    private ApplicationContext applicationContext;

    private static boolean useTextFallback = false;

    public static void main(String[] args) {
        try {
            log.info("Checking if initial setup is needed...");

            try {
                SetupWizard.runSetupIfNeeded();
                log.info("Setup completed using Lanterna UI");
            } catch (IOException e) {
                log.warn("Lanterna UI initialization failed: {}", e.getMessage());
                log.info("Falling back to text-based setup...");

                try {
                    SetupWizardTextFallback.runSetupIfNeeded();
                    useTextFallback = true;
                    log.info("Setup completed using text fallback");
                } catch (Exception fallbackException) {
                    log.error("Text fallback setup also failed: {}", fallbackException.getMessage());
                    System.err.println("Both UI and text-based setup failed.");
                    System.err.println("Please create application.properties manually or check the logs for details.");
                    System.exit(1);
                }
            } catch (Exception e) {
                log.error("Unexpected error during setup: {}", e.getMessage());
                log.info("Attempting text fallback due to unexpected error...");

                try {
                    SetupWizardTextFallback.runSetupIfNeeded();
                    useTextFallback = true;
                    log.info("Setup completed using text fallback after unexpected error");
                } catch (Exception fallbackException) {
                    log.error("Text fallback setup also failed: {}", fallbackException.getMessage());
                    System.err.println("Setup failed completely. Please create application.properties manually.");
                    System.exit(1);
                }
            }

            log.info("Starting Spring Boot application...");
            SpringApplication.run(App.class, args);

        } catch (Exception e) {
            log.error("Failed to start application", e);
            System.exit(1);
        }
    }

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        try {
            ClassPathResource resource = new ClassPathResource("build-info.properties");
            Properties buildProps = new Properties();
            try (InputStream input = resource.getInputStream()) {
                buildProps.load(input);
            }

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

    @Override
    public void run(ApplicationArguments args) throws Exception {
        log.info("=== ApplicationRunner.run() executing ===");
        log.info("Application context fully loaded - checking Gmail initialization...");

        if (useTextFallback) {
            SetupWizardTextFallback.setApplicationContext(applicationContext);
            try {
                log.info("Calling SetupWizardTextFallback.initializeGmailIfNeeded()...");
                SetupWizardTextFallback.initializeGmailIfNeeded();
                log.info("Gmail initialization check complete (text fallback)");
            } catch (Exception e) {
                log.warn("Gmail initialization encountered an issue (text fallback): {}", e.getMessage(), e);
            }
        } else {
            SetupWizard.setApplicationContext(applicationContext);
            try {
                log.info("Calling SetupWizard.initializeGmailIfNeeded()...");
                SetupWizard.initializeGmailIfNeeded();
                log.info("Gmail initialization check complete");
            } catch (Exception e) {
                log.warn("Gmail initialization encountered an issue: {}", e.getMessage(), e);
            }
        }

        log.info("Application startup sequence complete!");
    }
}
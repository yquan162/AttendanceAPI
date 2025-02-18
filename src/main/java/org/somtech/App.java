package org.somtech;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.config.DataSourceConfiguration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;

import java.io.Console;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Scanner;

@SpringBootApplication
@EntityScan(basePackages = {"org.somtech.model", "org.somtech.config"})
public class App implements ApplicationListener<ContextRefreshedEvent> {
    private static final Logger log = LoggerFactory.getLogger(App.class);

    @Value("${server.port:8080}")
    private int serverPort;

    private static String generateJwtSecret() {
        SecureRandom secureRandom = new SecureRandom();
        StringBuilder hexString = new StringBuilder(128);
        for (int i = 0; i < 128; i++) {
            hexString.append(String.format("%x", secureRandom.nextInt(16)));
        }
        return hexString.toString();
    }

    private static final String DEFAULT_PROPERTIES_TEMPLATE = """
            # JWT
            jwt.secret=%s
            jwt.expiration=14400
            
            # Rate limiting
            app.rate-limiter.login=5
            app.rate-limiter.registration=2
            app.rate-limiter.scan=10
            app.rate-limiter.absence-request=3
            app.rate-limiter.password-reset=1
            
            app.sysadmin.password=superpassword
            app.admin.password=password
            app.cors.allowed-origins=http://localhost:3000
            
            # OpenAPI Configuration
            app.openapi.title=Attendance System API
            app.openapi.version=0.3.1
            app.openapi.description=API documentation for Attendance System
            
            # Database
            spring.datasource.url=jdbc:postgresql://localhost:5432/attendance_db
            spring.datasource.username=%s
            spring.datasource.password=%s
            spring.jpa.hibernate.ddl-auto=validate
            
            # Flyway Configuration
            spring.flyway.enabled=true
            spring.flyway.locations=classpath:db/migration
            spring.flyway.baseline-on-migrate=true
            spring.flyway.validate-on-migrate=true
            spring.flyway.clean-disabled=true
            
            # Server
            server.port=8080
            """;

    private static class PostgresCredentials {
        String username;
        String password;

        PostgresCredentials(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }

    private static PostgresCredentials getPostgresCredentials() {
        Scanner scanner = new Scanner(System.in);
        Console console = System.console();

        while (true) {
            System.out.println("\nPlease enter PostgreSQL credentials:");

            System.out.print("Username: ");
            String username = scanner.nextLine();

            String password;
            if (console != null) {
                char[] passwordArray = console.readPassword("Password: ");
                password = new String(passwordArray);
            } else {
                System.out.print("Password: ");
                password = scanner.nextLine();
            }

            try {
                log.info("Testing PostgreSQL connection...");
                DataSourceConfiguration.validateAndInitializeDatabase(username, password);
                log.info("PostgreSQL connection successful!");
                return new PostgresCredentials(username, password);
            } catch (SQLException e) {
                log.error("Failed to connect to PostgreSQL: {}", e.getMessage());
                System.out.println("\nConnection failed. Would you like to try again? (y/n)");
                String response = scanner.nextLine();
                if (!response.toLowerCase().startsWith("y")) {
                    log.error("User aborted configuration");
                    System.exit(1);
                }
            }
        }
    }

    public static void main(String[] args) {
        createDefaultPropertiesIfMissing();
        try {
            SpringApplication.run(App.class, args);
        } catch (Exception e) {
            log.error("Failed to start application", e);
            System.exit(1);
        }
    }

    private static void createDefaultPropertiesIfMissing() {
        Path propertiesPath = Paths.get("application.properties");

        if (!Files.exists(propertiesPath)) {
            log.info("No application.properties found. Creating default configuration...");
            try {
                String jwtSecret = generateJwtSecret();

                // Get PostgreSQL credentials
                System.out.println("\nNo configuration file found. Initial setup required.");
                PostgresCredentials credentials = getPostgresCredentials();

                // Format properties file with credentials
                String properties = String.format(DEFAULT_PROPERTIES_TEMPLATE,
                        jwtSecret,
                        credentials.username,
                        credentials.password
                );

                Files.writeString(propertiesPath, properties);
                log.info("Created application.properties with provided database configuration.");
                log.warn("Please update the default admin credentials for security.");
            } catch (IOException e) {
                log.error("Failed to create application.properties", e);
                System.exit(1);
            }
        }
    }

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        log.info("Application started on port: {}", serverPort);
    }
}
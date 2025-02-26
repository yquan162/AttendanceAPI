package org.somtech.ui;

import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.gui2.*;
import com.googlecode.lanterna.gui2.dialogs.MessageDialogBuilder;
import com.googlecode.lanterna.gui2.dialogs.MessageDialogButton;
import com.googlecode.lanterna.screen.Screen;
import com.googlecode.lanterna.screen.TerminalScreen;
import com.googlecode.lanterna.terminal.DefaultTerminalFactory;
import com.googlecode.lanterna.terminal.Terminal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.config.DataSourceConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.sql.SQLException;

public class SetupWizard {
    private static final Logger log = LoggerFactory.getLogger(SetupWizard.class);
    private static Screen screen;
    private static WindowBasedTextGUI textGUI;

    private static final String DEFAULT_PROPERTIES_TEMPLATE = """
            # JWT Configuration
            jwt.secret=%s
            jwt.expiration=3600
            jwt.refresh.expiration=7
            
            # Rate limiting per endpoint (requests per second)
            app.rate-limiter.login=5
            app.rate-limiter.registration=2
            app.rate-limiter.scan=10
            app.rate-limiter.absence-request=3
            app.rate-limiter.password-reset=1
            app.rate-limiter.refresh-token=10
            
            # IP-based rate limiting
            app.rate-limiter.ip.max-requests=100
            app.rate-limiter.ip.window-minutes=15
            app.rate-limiter.ip.block-minutes=30
            
            # Admin credentials
            app.sysadmin.password=%s
            app.admin.password=%s
            
            # CORS configuration
            app.cors.allowed-origins=http://localhost:3000
            
            # OpenAPI Configuration
            app.openapi.title=Attendance System API
            app.openapi.version=0.3.16
            app.openapi.description=API documentation for Attendance System
            
            # Database Configuration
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
            
            # Server Configuration
            server.port=8080
            
            # Spring
            spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect
            spring.jpa.show-sql=true
            
            # Actuator endpoints for monitoring
            management.endpoints.web.exposure.include=health,info
            management.endpoint.health.show-details=when_authorized
            """;

    public static void runSetupIfNeeded() throws IOException {
        String currentDir = System.getProperty("user.dir") + "\\src\\main\\resources\\";;
        Path propertiesPath = Paths.get("application.properties");
        Path devPropertiesPath = Paths.get(currentDir, "application.properties");

        boolean propertiesExists = Files.exists(propertiesPath);
        boolean devPropertiesExists = Files.exists(devPropertiesPath);

        // For debugging
        log.info("Properties path exists: {}", propertiesExists);
        log.info("Dev properties path exists: {}", devPropertiesExists);

        if (!propertiesExists && !devPropertiesExists) {
            initializeLanterna();
            try {
                runSetupWizard(propertiesPath);
            } finally {
                if (screen != null) {
                    screen.stopScreen();
                }
            }
        }
    }

    private static void initializeLanterna() throws IOException {
        DefaultTerminalFactory terminalFactory = new DefaultTerminalFactory();

        // Configure for Windows
        if (System.getProperty("os.name").toLowerCase().contains("win")) {
            terminalFactory.setPreferTerminalEmulator(true);
            terminalFactory.setForceAWTOverSwing(true);
        }

        try {
            Terminal terminal = terminalFactory.createTerminal();
            screen = new TerminalScreen(terminal);
            screen.startScreen();
            textGUI = new MultiWindowTextGUI(screen);
        } catch (IOException e) {
            log.error("Failed to initialize terminal: {}", e.getMessage());
            // Fallback to SwingTerminal if regular terminal creation fails
            terminalFactory.setPreferTerminalEmulator(true);
            Terminal terminal = terminalFactory.createTerminal();
            screen = new TerminalScreen(terminal);
            screen.startScreen();
            textGUI = new MultiWindowTextGUI(screen);
        }
    }

    private static void runSetupWizard(Path propertiesPath) throws IOException {
        showWelcomeMessage();
        PostgresCredentials credentials = getPostgresCredentials();

        String properties = String.format(DEFAULT_PROPERTIES_TEMPLATE,
                generateJwtSecret(),
                generatePassword(),
                generatePassword(),
                credentials.username,
                credentials.password);

        Files.writeString(propertiesPath, properties);
        showCompletionMessage();
    }

    private static void showWelcomeMessage() {
        new MessageDialogBuilder()
                .setTitle("Initial System Setup")
                .setText("Welcome to the setup wizard!\n\n" +
                        "This wizard will help you:\n" +
                        "1. Create application.properties\n" +
                        "2. Generate secure JWT secret\n" +
                        "3. Configure database connection\n" +
                        "4. Set up rate limiting and security features\n" +
                        "5. Create default admin accounts")
                .addButton(MessageDialogButton.OK)
                .build()
                .showDialog(textGUI);
    }

    private static void showCompletionMessage() {
        new MessageDialogBuilder()
                .setTitle("Setup Complete")
                .setText("Setup completed successfully!\n\n" +
                        "IMPORTANT SECURITY NOTES:\n" +
                        "1. Change default admin passwords immediately\n" +
                        "2. Keep the JWT secret secure\n" +
                        "3. Review database permissions\n" +
                        "4. Adjust rate limiting settings if needed for your environment")
                .addButton(MessageDialogButton.OK)
                .build()
                .showDialog(textGUI);
    }

    private static String generateJwtSecret() {
        SecureRandom secureRandom = new SecureRandom();
        StringBuilder hexString = new StringBuilder(128);
        for (int i = 0; i < 128; i++) {
            hexString.append(String.format("%x", secureRandom.nextInt(16)));
        }
        return hexString.toString();
    }

    private static String generatePassword() {
        SecureRandom secureRandom = new SecureRandom();
        StringBuilder hexString = new StringBuilder(16);
        for (int i = 0; i < 16; i++) {
            hexString.append(String.format("%x", secureRandom.nextInt(16)));
        }
        return hexString.toString();
    }

    private static PostgresCredentials getPostgresCredentials() {
        while (true) {
            Panel panel = new Panel();
            panel.setLayoutManager(new GridLayout(2));

            panel.addComponent(new Label("Username:"));
            TextBox usernameBox = new TextBox();
            panel.addComponent(usernameBox);

            panel.addComponent(new Label("Password:"));
            TextBox passwordBox = new TextBox().setMask('*');
            panel.addComponent(passwordBox);

            BasicWindow window = new BasicWindow("PostgreSQL Configuration");
            window.setComponent(panel);

            Button submitButton = new Button("Submit", () -> window.close());
            panel.addComponent(new EmptySpace(new TerminalSize(0, 0)));
            panel.addComponent(submitButton);

            window.setHints(java.util.Arrays.asList(Window.Hint.CENTERED));
            textGUI.addWindowAndWait(window);

            String username = usernameBox.getText();
            String password = passwordBox.getText();

            try {
                DataSourceConfiguration.validateAndInitializeDatabase(username, password);
                new MessageDialogBuilder()
                        .setTitle("Success")
                        .setText("Successfully connected to PostgreSQL!")
                        .addButton(MessageDialogButton.OK)
                        .build()
                        .showDialog(textGUI);
                return new PostgresCredentials(username, password);
            } catch (SQLException e) {
                MessageDialogButton result = new MessageDialogBuilder()
                        .setTitle("Connection Failed")
                        .setText("Error: " + e.getMessage() + "\n\nTry again?")
                        .addButton(MessageDialogButton.Yes)
                        .addButton(MessageDialogButton.No)
                        .build()
                        .showDialog(textGUI);

                if (result == MessageDialogButton.No) {
                    try {
                        screen.stopScreen();
                    } catch (IOException ex) {
                        log.error("Failed to stop screen", ex);
                    }
                    log.error("User aborted setup. Please retry setup or manually create application.properties");
                    System.exit(1);
                }
            }
        }
    }

    private static class PostgresCredentials {
        String username;
        String password;

        PostgresCredentials(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }
}
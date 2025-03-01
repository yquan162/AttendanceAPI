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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.sql.SQLException;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class SetupWizard {
    private static final Logger log = LoggerFactory.getLogger(SetupWizard.class);
    private static Screen screen;
    private static WindowBasedTextGUI textGUI;

    private static final String DEFAULT_PROPERTIES_TEMPLATE = """
            # JWT Configuration
            jwt.algorithm=RS512
            jwt.key-size=4096
            jwt.key-directory=%s
            jwt.private-key-filename=jwt_private.key
            jwt.public-key-filename=jwt_public.key
            jwt.expiration=14400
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
            app.openapi.version=0.4.0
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
        String currentDir = System.getProperty("user.dir");
        Path propertiesPath = Paths.get(currentDir, "application.properties");
        Path devPropertiesPath = Paths.get(currentDir, "src", "main", "resources", "application.properties");

        boolean propertiesExists = Files.exists(propertiesPath);
        boolean devPropertiesExists = Files.exists(devPropertiesPath);

        // For debugging
        log.info("Properties path exists: {}", propertiesExists);
        log.info("Dev properties path exists: {}", devPropertiesExists);

        if (!propertiesExists && !devPropertiesExists) {
            initializeLanterna();
            try {
                runSetupWizard(propertiesPath);
            } catch (Exception e) {
                log.error("Error during setup: {}", e.getMessage(), e);
                if (screen != null) {
                    try {
                        new MessageDialogBuilder()
                                .setTitle("Setup Error")
                                .setText("An error occurred during setup: " + e.getMessage() +
                                        "\n\nPlease check the logs for more details.")
                                .addButton(MessageDialogButton.OK)
                                .build()
                                .showDialog(textGUI);
                    } catch (Exception dialogEx) {
                        log.error("Failed to show error dialog: {}", dialogEx.getMessage());
                    }
                }
            } finally {
                if (screen != null) {
                    try {
                        screen.stopScreen();
                    } catch (IOException e) {
                        log.error("Failed to stop screen: {}", e.getMessage());
                    }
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
        String keyDirectory = getRsaKeyDirectory();

        // Normalize the key directory for storing in properties
        if (keyDirectory != null && !keyDirectory.equals("keys")) {
            // Use standard directory separator for storage
            keyDirectory = keyDirectory.replace('\\', '/');

            try {
                generateRsaKeys(keyDirectory);
            } catch (Exception e) {
                log.error("Failed to generate RSA keys: {}", e.getMessage());
                showErrorMessage("RSA Key Generation Error",
                        "Failed to generate RSA keys: " + e.getMessage() +
                                "\n\nThe application will continue, but you will need to generate keys manually.");

                // Fallback to default directory
                keyDirectory = "keys";
            }
        } else {
            // Default key directory to be handled by auto generation
            keyDirectory = "keys";
        }

        String properties = String.format(DEFAULT_PROPERTIES_TEMPLATE,
                keyDirectory,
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
                        "2. Configure database connection\n" +
                        "3. Set up RSA keys for JWT authentication\n" +
                        "4. Configure rate limiting and security features\n" +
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
                        "2. Keep the JWT RSA private key secure\n" +
                        "3. Review database permissions\n" +
                        "4. Adjust rate limiting settings if needed for your environment")
                .addButton(MessageDialogButton.OK)
                .build()
                .showDialog(textGUI);
    }

    private static void showErrorMessage(String title, String message) {
        new MessageDialogBuilder()
                .setTitle(title)
                .setText(message)
                .addButton(MessageDialogButton.OK)
                .build()
                .showDialog(textGUI);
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

    private static String getRsaKeyDirectory() {
        // Ask if user wants to customize key location
        MessageDialogButton choice = new MessageDialogBuilder()
                .setTitle("RSA Key Location")
                .setText("Would you like to specify a custom location for RSA key storage?\n\n" +
                        "If you choose 'No', keys will be generated automatically in the\n" +
                        "application directory under 'keys' folder.")
                .addButton(MessageDialogButton.Yes)
                .addButton(MessageDialogButton.No)
                .build()
                .showDialog(textGUI);

        if (choice == MessageDialogButton.No) {
            return "keys"; // Use default location
        }

        // Create a reference to hold our directory selection
        AtomicReference<String> selectedDir = new AtomicReference<>(
                new File("keys").getAbsolutePath());
        AtomicBoolean confirmed = new AtomicBoolean(false);

        try {
            // Simple text input for directory
            TextInputDialog directoryDialog = new TextInputDialog(
                    "RSA Key Directory",
                    "Enter the full path where RSA keys should be stored:\n" +
                            "(Use forward slashes, even on Windows, e.g., C:/keys)",
                    selectedDir.get());

            String dirPath = directoryDialog.showDialog(textGUI);

            if (dirPath != null && !dirPath.isBlank()) {
                // Validate the path
                if (isValidPath(dirPath)) {
                    selectedDir.set(dirPath);
                    confirmed.set(true);
                } else {
                    showErrorMessage("Invalid Path",
                            "The path contains invalid characters.\n" +
                                    "Please use simple paths with forward slashes.");
                    return "keys"; // Default if invalid
                }
            }

            if (confirmed.get()) {
                return selectedDir.get();
            } else {
                return "keys"; // Default if canceled
            }
        } catch (Exception e) {
            log.error("Error in RSA key directory dialog: {}", e.getMessage());
            showErrorMessage("Error", "Could not get key directory: " + e.getMessage() +
                    "\nUsing default directory instead.");
            return "keys";
        }
    }

    private static boolean isValidPath(String path) {
        // Basic validation to catch problematic characters
        // This is a simplified check - real validation depends on OS
        return !path.contains("<") &&
                !path.contains(">") &&
                !path.contains("\"") &&
                !path.contains("|") &&
                !path.contains("?") &&
                !path.contains("*");
    }

    private static void generateRsaKeys(String directory) throws Exception {
        // Use File API for better cross-platform support
        File keyDir = new File(directory);
        if (!keyDir.exists()) {
            boolean created = keyDir.mkdirs();
            if (!created) {
                throw new IOException("Could not create directory: " + directory);
            }
        }

        File privateKeyFile = new File(keyDir, "jwt_private.key");
        File publicKeyFile = new File(keyDir, "jwt_public.key");
        File privateKeyPemFile = new File(keyDir, "jwt_private.pem");
        File publicKeyPemFile = new File(keyDir, "jwt_public.pem");

        // Generate key pair
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(4096, new SecureRandom()); // Always use 4096 for best security
        KeyPair keyPair = keyGen.generateKeyPair();

        // Save private key in DER format
        PKCS8EncodedKeySpec privateKeySpec = new PKCS8EncodedKeySpec(keyPair.getPrivate().getEncoded());
        Files.write(privateKeyFile.toPath(), privateKeySpec.getEncoded());
        setRestrictedPermissions(privateKeyFile);

        // Save public key in DER format
        X509EncodedKeySpec publicKeySpec = new X509EncodedKeySpec(keyPair.getPublic().getEncoded());
        Files.write(publicKeyFile.toPath(), publicKeySpec.getEncoded());

        // Save PEM versions for interoperability
        savePemFile(privateKeyPemFile, "PRIVATE KEY", keyPair.getPrivate().getEncoded());
        setRestrictedPermissions(privateKeyPemFile);
        savePemFile(publicKeyPemFile, "PUBLIC KEY", keyPair.getPublic().getEncoded());

        log.info("RSA key pair generated in: {}", keyDir.getAbsolutePath());

        // Show confirmation
        new MessageDialogBuilder()
                .setTitle("RSA Keys Generated")
                .setText("RSA key pair successfully generated in:\n" + keyDir.getAbsolutePath())
                .addButton(MessageDialogButton.OK)
                .build()
                .showDialog(textGUI);
    }

    private static void setRestrictedPermissions(File file) {
        try {
            // Make the file readable/writable only by owner
            boolean result = file.setReadable(false, false) && // Not readable by anyone
                    file.setReadable(true, true) &&  // Readable by owner
                    file.setWritable(false, false) && // Not writable by anyone
                    file.setWritable(true, true);    // Writable by owner

            if (!result) {
                log.warn("Could not set restrictive permissions on: {}", file.getPath());
            }
        } catch (Exception e) {
            // This may fail on some platforms
            log.warn("Failed to set restricted permissions on: {}", file.getPath(), e);
        }
    }

    private static void savePemFile(File file, String type, byte[] encoded) throws IOException {
        String encodedKey = Base64.getEncoder().encodeToString(encoded);
        StringBuilder pemBuilder = new StringBuilder();
        pemBuilder.append("-----BEGIN ").append(type).append("-----\n");

        int lineLength = 64;
        for (int i = 0; i < encodedKey.length(); i += lineLength) {
            int end = Math.min(i + lineLength, encodedKey.length());
            pemBuilder.append(encodedKey, i, end).append('\n');
        }

        pemBuilder.append("-----END ").append(type).append("-----\n");
        Files.writeString(file.toPath(), pemBuilder.toString());
    }

    /**
     * Simple dialog for text input
     */
    private static class TextInputDialog {
        private final String title;
        private final String description;
        private final String initialValue;

        public TextInputDialog(String title, String description, String initialValue) {
            this.title = title;
            this.description = description;
            this.initialValue = initialValue;
        }

        public String showDialog(WindowBasedTextGUI textGUI) {
            BasicWindow window = new BasicWindow(title);
            Panel panel = new Panel();
            panel.setLayoutManager(new GridLayout(1));

            panel.addComponent(new Label(description));

            final TextBox textBox = new TextBox(new TerminalSize(60, 1));
            textBox.setText(initialValue);
            panel.addComponent(textBox);

            Panel buttonPanel = new Panel();
            buttonPanel.setLayoutManager(new GridLayout(2));

            final AtomicReference<String> result = new AtomicReference<>();

            Button okButton = new Button("OK", () -> {
                result.set(textBox.getText());
                window.close();
            });

            Button cancelButton = new Button("Cancel", () -> {
                result.set(null);
                window.close();
            });

            buttonPanel.addComponent(okButton);
            buttonPanel.addComponent(cancelButton);
            panel.addComponent(buttonPanel);

            window.setComponent(panel);
            window.setHints(java.util.Arrays.asList(Window.Hint.CENTERED));

            textGUI.addWindowAndWait(window);
            return result.get();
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
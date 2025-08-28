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
import org.somtech.service.EmailService;
import org.springframework.context.ApplicationContext;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Base64;

public class SetupWizard {
    private static final Logger log = LoggerFactory.getLogger(SetupWizard.class);
    private static Screen screen;
    private static WindowBasedTextGUI textGUI;
    private static ApplicationContext applicationContext;

    private static final String DEFAULT_PROPERTIES_TEMPLATE = """
            # JWT Configuration
            jwt.algorithm=RS512
            jwt.key-size=4096
            jwt.key-directory=%s
            jwt.private-key-filename=jwt_private.key
            jwt.public-key-filename=jwt_public.key
            jwt.expiration=14400
            jwt.refresh.expiration=7
            
            # TOTP Encryption Configuration
            totp.encryption.key=%s
            totp.encryption.salt=%s
            
            # Rate limiting per endpoint (requests per second)
            app.rate-limiter.login=5
            app.rate-limiter.registration=2
            app.rate-limiter.scan=10
            app.rate-limiter.absence-request=3
            app.rate-limiter.password-reset=1
            app.rate-limiter.refresh-token=10
            
            # IP-based rate limiting
            app.rate-limiter.ip.max-requests=32768
            app.rate-limiter.ip.window-minutes=10
            app.rate-limiter.ip.block-minutes=30
            
            # Admin credentials
            app.sysadmin.password=%s
            app.admin.password=%s
            
            # CORS configuration
            app.cors.allowed-origins=http://localhost:3000
            
            # OpenAPI Configuration
            app.openapi.title=Attendance System API
            app.openapi.version=1.0.1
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
            spring.jpa.show-sql=false
            
            # Actuator endpoints for monitoring
            management.endpoints.web.exposure.include=health,info,metrics,caches
            management.endpoint.health.show-details=when_authorized
            management.endpoint.metrics.enabled=true
            
            # Enable cache debugging logs
            logging.level.org.springframework.cache=DEBUG
            
            # Enable Caffeine cache statistics
            spring.cache.caffeine.spec=recordStats
            
            # Disable ANSI on output
            spring.output.ansi.enabled=never
            
            # Trie cache refresh period
            user.autocomplete.refresh.rate=3600000
            
            # Email Configuration
            spring.mail.host=smtp.example.com
            spring.mail.port=587
            spring.mail.username=your-email@example.com
            spring.mail.password=your-password
            spring.mail.properties.mail.smtp.auth=true
            spring.mail.properties.mail.smtp.starttls.enable=true
                        
            # Scheduler configuration
            spring.task.scheduling.pool.size=5
            """;

    /**
     * Set the Spring ApplicationContext for accessing services
     * Call this from your main application after Spring context is loaded
     */
    public static void setApplicationContext(ApplicationContext context) {
        applicationContext = context;
    }

    public static void runSetupIfNeeded() throws IOException {
        String currentDir = System.getProperty("user.dir");
        Path propertiesPath = Paths.get(currentDir, "application.properties");
        Path devPropertiesPath = Paths.get(currentDir, "src", "main", "resources", "application.properties");
        Path credentialsPath = Paths.get(currentDir, "src", "main", "resources", "credentials.json");

        boolean propertiesExists = Files.exists(propertiesPath);
        boolean devPropertiesExists = Files.exists(devPropertiesPath);
        boolean credentialsExists = Files.exists(credentialsPath);

        log.info("Properties path exists: {}", propertiesExists);
        log.info("Dev properties path exists: {}", devPropertiesExists);
        log.info("Credentials path exists: {}", credentialsExists);

        if (!propertiesExists && !devPropertiesExists) {
            // Full setup needed
            initializeLanterna();
            try {
                runSetupWizard(propertiesPath);
            } catch (Exception e) {
                log.error("Error during setup: {}", e.getMessage(), e);
                if (screen != null) {
                    try {
                        showErrorMessage("Setup Error",
                                "An error occurred during setup: " + e.getMessage() +
                                        "\n\nPlease check the logs for more details.");
                    } catch (Exception dialogEx) {
                        log.error("Failed to show error dialog: {}", dialogEx.getMessage());
                    }
                }
            } finally {
                cleanupLanterna();
            }
        } else if (!credentialsExists) {
            // Only credentials setup needed
            initializeLanterna();
            try {
                configureEmailCredentials();
                showCredentialsConfiguredMessage();
            } catch (Exception e) {
                log.error("Error during credentials setup: {}", e.getMessage(), e);
                if (screen != null) {
                    try {
                        showErrorMessage("Credentials Setup Error",
                                "An error occurred during credentials setup: " + e.getMessage() +
                                        "\n\nPlease check the logs for more details.");
                    } catch (Exception dialogEx) {
                        log.error("Failed to show error dialog: {}", dialogEx.getMessage());
                    }
                }
            } finally {
                cleanupLanterna();
            }
        }
    }

    /**
     * Initialize Gmail OAuth after Spring context is loaded
     * This should be called from your main application
     */
    public static void initializeGmailIfNeeded() {
        String currentDir = System.getProperty("user.dir");
        Path credentialsPath = Paths.get(currentDir, "src", "main", "resources", "credentials.json");

        if (!Files.exists(credentialsPath)) {
            log.info("Gmail credentials not found - email service will not be available");
            return;
        }

        if (applicationContext == null) {
            log.warn("Spring ApplicationContext not available - cannot initialize Gmail");
            return;
        }

        try {
            EmailService emailService = applicationContext.getBean(EmailService.class);

            // Check if already initialized
            if (emailService.isGmailInitialized()) {
                log.info("Gmail service already initialized");
                return;
            }

            initializeLanterna();
            try {
                initializeGmailWithGUI(emailService);
            } finally {
                cleanupLanterna();
            }

        } catch (Exception e) {
            log.error("Failed to initialize Gmail service: {}", e.getMessage());
        }
    }

    private static void initializeGmailWithGUI(EmailService emailService) {
        MessageDialogButton choice = new MessageDialogBuilder()
                .setTitle("Gmail Service Initialization")
                .setText("Would you like to initialize Gmail OAuth now?\n\n" +
                        "This will open a browser window for Google authorization.\n" +
                        "Email notifications will not work until this is completed.\n\n" +
                        "You can skip this and initialize Gmail later.")
                .addButton(MessageDialogButton.Yes)
                .addButton(MessageDialogButton.No)
                .build()
                .showDialog(textGUI);

        if (choice == MessageDialogButton.Yes) {
            try {
                new MessageDialogBuilder()
                        .setTitle("Gmail Authorization")
                        .setText("A browser window will open for Google authorization.\n\n" +
                                "Steps:\n" +
                                "1. Complete the OAuth flow in your browser\n" +
                                "2. Grant the requested permissions\n" +
                                "3. Return here when authorization is complete\n\n" +
                                "Click OK to proceed...")
                        .addButton(MessageDialogButton.OK)
                        .build()
                        .showDialog(textGUI);

                // Initialize Gmail service - this will trigger OAuth
                emailService.initializeConnection();

                new MessageDialogBuilder()
                        .setTitle("Gmail Initialized Successfully")
                        .setText("Gmail service has been successfully initialized!\n\n" +
                                "Email notifications are now ready to use.\n" +
                                "The application will remember this authorization.")
                        .addButton(MessageDialogButton.OK)
                        .build()
                        .showDialog(textGUI);

                log.info("Gmail OAuth initialization completed successfully");

            } catch (Exception e) {
                log.error("Failed to initialize Gmail service: {}", e.getMessage());

                String errorMessage = e.getMessage();
                if (errorMessage.contains("credentials.json")) {
                    errorMessage = "Gmail credentials file issue. Please check your credentials.json file.";
                } else if (errorMessage.contains("OAuth")) {
                    errorMessage = "OAuth authorization failed. Please try again and complete the browser authorization.";
                } else if (errorMessage.contains("network") || errorMessage.contains("connection")) {
                    errorMessage = "Network connection issue. Please check your internet connection.";
                }

                new MessageDialogBuilder()
                        .setTitle("Gmail Initialization Failed")
                        .setText("Failed to initialize Gmail service:\n\n" + errorMessage +
                                "\n\nEmail notifications will not work until Gmail is successfully initialized.\n" +
                                "You can retry this later from the application menu.")
                        .addButton(MessageDialogButton.OK)
                        .build()
                        .showDialog(textGUI);
            }
        } else {
            new MessageDialogBuilder()
                    .setTitle("Gmail Initialization Skipped")
                    .setText("Gmail initialization has been skipped.\n\n" +
                            "Email notifications will not work until Gmail OAuth is completed.\n" +
                            "You can initialize Gmail later through the application.")
                    .addButton(MessageDialogButton.OK)
                    .build()
                    .showDialog(textGUI);

            log.info("User chose to skip Gmail OAuth initialization");
        }
    }

    private static void initializeLanterna() throws IOException {
        DefaultTerminalFactory terminalFactory = new DefaultTerminalFactory();
        terminalFactory.setTerminalEmulatorTitle("Task Management System - Setup");

        // Try console terminal first if available
        try {
            if (System.console() != null && System.getenv("TERM") != null) {
                terminalFactory.setForceTextTerminal(true);
                Terminal terminal = terminalFactory.createTerminal();
                screen = new TerminalScreen(terminal);
                screen.startScreen();
                textGUI = new MultiWindowTextGUI(screen);
                log.info("Using console terminal");
                return;
            }
        } catch (Exception e) {
            log.debug("Console terminal initialization failed: {}", e.getMessage());
        }

        // Try terminal emulator with OS-specific settings
        try {
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                terminalFactory.setPreferTerminalEmulator(true);
                terminalFactory.setForceAWTOverSwing(true);
            } else {
                terminalFactory.setPreferTerminalEmulator(true);
            }

            Terminal terminal = terminalFactory.createTerminal();
            screen = new TerminalScreen(terminal);
            screen.startScreen();
            textGUI = new MultiWindowTextGUI(screen);
            log.info("Using terminal emulator");
            return;
        } catch (IOException e) {
            log.warn("Terminal emulator initialization failed: {}", e.getMessage());
        }

        // Final fallback: force terminal emulator
        try {
            terminalFactory = new DefaultTerminalFactory(); // Reset factory
            terminalFactory.setTerminalEmulatorTitle("Task Management System - Setup");
            terminalFactory.setPreferTerminalEmulator(true);

            Terminal terminal = terminalFactory.createTerminalEmulator();
            screen = new TerminalScreen(terminal);
            screen.startScreen();
            textGUI = new MultiWindowTextGUI(screen);
            log.info("Using forced terminal emulator");
        } catch (Exception e) {
            log.error("All terminal initialization methods failed: {}", e.getMessage());
            throw new IOException("Cannot initialize any terminal type: " + e.getMessage());
        }
    }

    private static void cleanupLanterna() {
        if (screen != null) {
            try {
                screen.stopScreen();
            } catch (IOException e) {
                log.error("Failed to stop screen: {}", e.getMessage());
            }
        }
    }

    private static void runSetupWizard(Path propertiesPath) throws IOException {
        showWelcomeMessage();
        PostgresCredentials credentials = getPostgresCredentials();
        String keyDirectory = getRsaKeyDirectory();

        if (keyDirectory != null && !keyDirectory.equals("keys")) {
            keyDirectory = keyDirectory.replace('\\', '/');

            try {
                generateRsaKeys(keyDirectory);
            } catch (Exception e) {
                log.error("Failed to generate RSA keys: {}", e.getMessage());
                showErrorMessage("RSA Key Generation Error",
                        "Failed to generate RSA keys: " + e.getMessage() +
                                "\n\nThe application will continue, but you will need to generate keys manually.");
                keyDirectory = "keys";
            }
        } else {
            keyDirectory = "keys";
        }

        configureEmailCredentials();

        String properties = String.format(DEFAULT_PROPERTIES_TEMPLATE,
                keyDirectory,
                generateRandomHex(256),
                generateRandomHex(256),
                generateRandomHex(16),
                generateRandomHex(16),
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
                        "4. Configure Gmail OAuth2 credentials\n" +
                        "5. Configure rate limiting and security features\n" +
                        "6. Create default admin accounts\n\n" +
                        "Gmail OAuth will be initialized after the application starts.")
                .addButton(MessageDialogButton.OK)
                .build()
                .showDialog(textGUI);
    }

    private static void showCompletionMessage() {
        new MessageDialogBuilder()
                .setTitle("Setup Complete")
                .setText("Initial setup completed successfully!\n\n" +
                        "IMPORTANT SECURITY NOTES:\n" +
                        "1. Change default admin passwords immediately\n" +
                        "2. Keep the JWT RSA private key secure\n" +
                        "3. Review database permissions\n" +
                        "4. Adjust rate limiting settings if needed\n\n" +
                        "Gmail OAuth will be initialized when the application starts.")
                .addButton(MessageDialogButton.OK)
                .build()
                .showDialog(textGUI);
    }

    private static void showCredentialsConfiguredMessage() {
        new MessageDialogBuilder()
                .setTitle("Credentials Configured")
                .setText("Gmail credentials have been configured successfully!\n\n" +
                        "Gmail OAuth will be initialized when the application starts.\n" +
                        "You will be prompted to complete the authorization process.")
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

    // ... [Keep all your existing private methods unchanged] ...
    // configureEmailCredentials(), selectCredentialsFile(), enterCredentialsManually(),
    // copyCredentialsFile(), validateAndSaveCredentials(), validateCredentialsJson(),
    // createResourcesCredentialsPath(), generateRandomHex(), getPostgresCredentials(),
    // getRsaKeyDirectory(), isValidPath(), generateRsaKeys(), setRestrictedPermissions(),
    // savePemFile(), PostgresCredentials class

    private static void configureEmailCredentials() {
        BasicWindow window = new BasicWindow("Email Service Configuration");
        Panel panel = new Panel();
        panel.setLayoutManager(new GridLayout(1));

        panel.addComponent(new Label("Gmail OAuth2 service requires a credentials.json file."));
        panel.addComponent(new Label("This is required for the application to function."));
        panel.addComponent(new Label(""));
        panel.addComponent(new Label("Choose how to provide the credentials:"));

        Panel buttonPanel = new Panel();
        buttonPanel.setLayoutManager(new GridLayout(1).setHorizontalSpacing(1));

        final String[] choice = {null};

        Button selectFileButton = new Button("Select File", () -> {
            choice[0] = "file";
            window.close();
        });

        Button enterTextButton = new Button("Enter JSON Text", () -> {
            choice[0] = "text";
            window.close();
        });

        Button exitButton = new Button("Exit Application", () -> {
            choice[0] = "exit";
            window.close();
        });

        buttonPanel.addComponent(selectFileButton);
        buttonPanel.addComponent(enterTextButton);
        buttonPanel.addComponent(exitButton);

        panel.addComponent(buttonPanel);
        window.setComponent(panel);
        window.setHints(Arrays.asList(Window.Hint.CENTERED, Window.Hint.MODAL));

        textGUI.addWindowAndWait(window);

        if ("file".equals(choice[0])) {
            if (!selectCredentialsFile()) {
                configureEmailCredentials();
            }
        } else if ("text".equals(choice[0])) {
            if (!enterCredentialsManually()) {
                configureEmailCredentials();
            }
        } else {
            try {
                if (screen != null) {
                    screen.stopScreen();
                }
            } catch (IOException e) {
                log.error("Failed to stop screen: {}", e.getMessage());
            }
            log.error("User chose to exit without providing credentials");
            System.exit(1);
        }
    }

    private static boolean selectCredentialsFile() {
        try {
            String selectedFile = selectCredentialsFileSimple();

            if (selectedFile != null) {
                return copyCredentialsFile(selectedFile);
            } else {
                new MessageDialogBuilder()
                        .setTitle("File Selection Cancelled")
                        .setText("No file selected. Please try again.")
                        .addButton(MessageDialogButton.OK)
                        .build()
                        .showDialog(textGUI);
                return false;
            }

        } catch (Exception e) {
            log.error("Error in credentials file selection: {}", e.getMessage());
            showErrorMessage("File Selection Error",
                    "Error selecting credentials file: " + e.getMessage());
            return false;
        }
    }

    private static String selectCredentialsFileSimple() {
        BasicWindow window = new BasicWindow("Select credentials.json File");
        Panel panel = new Panel();
        panel.setLayoutManager(new GridLayout(1));

        panel.addComponent(new Label("Enter the full path to your credentials.json file:"));
        panel.addComponent(new Label("Example: C:\\Users\\YourName\\Downloads\\credentials.json"));
        panel.addComponent(new Label("Or use the directory browser and then type the filename."));

        TextBox pathTextBox = new TextBox(new TerminalSize(60, 1));
        panel.addComponent(pathTextBox);

        Button browseButton = new Button("Browse Directory", () -> {
            try {
                DirectoryBrowserDialog browser = new DirectoryBrowserDialog(
                        "Select Directory containing credentials.json",
                        "Navigate to the directory containing your credentials.json file:",
                        System.getProperty("user.home"));

                String selectedDir = browser.showDialog(textGUI);
                if (selectedDir != null) {
                    String fullPath = selectedDir + File.separator + "credentials.json";
                    pathTextBox.setText(fullPath);
                }
            } catch (Exception e) {
                log.error("Error in directory browser: {}", e.getMessage());
            }
        });

        Panel buttonPanel = new Panel();
        buttonPanel.setLayoutManager(new GridLayout(3).setHorizontalSpacing(1));

        final String[] selectedPath = {null};

        Button selectButton = new Button("Select", () -> {
            String path = pathTextBox.getText().trim();
            if (path.isEmpty()) {
                showErrorMessage("No Path", "Please enter a file path.");
                return;
            }

            File file = new File(path);
            if (!file.exists()) {
                showErrorMessage("File Not Found", "The specified file does not exist:\n" + path);
                return;
            }

            if (!file.isFile()) {
                showErrorMessage("Not a File", "The specified path is not a file:\n" + path);
                return;
            }

            selectedPath[0] = path;
            window.close();
        });

        Button cancelButton = new Button("Cancel", window::close);

        buttonPanel.addComponent(browseButton);
        buttonPanel.addComponent(selectButton);
        buttonPanel.addComponent(cancelButton);

        panel.addComponent(buttonPanel);
        window.setComponent(panel);
        window.setHints(Arrays.asList(Window.Hint.CENTERED, Window.Hint.MODAL));

        textGUI.addWindowAndWait(window);
        return selectedPath[0];
    }

    private static boolean enterCredentialsManually() {
        BasicWindow window = new BasicWindow("Enter credentials.json");
        Panel panel = new Panel();
        panel.setLayoutManager(new GridLayout(1));

        panel.addComponent(new Label("Enter your credentials.json content below:"));
        panel.addComponent(new Label("(Copy the entire JSON from Google Cloud Console)"));
        panel.addComponent(new Label("Use the Paste button to paste from clipboard"));

        TextBox jsonTextBox = new TextBox(new TerminalSize(60, 15));
        jsonTextBox.setVerticalFocusSwitching(false);
        panel.addComponent(jsonTextBox);

        Panel buttonPanel = new Panel();
        buttonPanel.setLayoutManager(new GridLayout(3).setHorizontalSpacing(1));

        final boolean[] success = {false};

        Button pasteButton = new Button("Paste from Clipboard", () -> {
            try {
                java.awt.datatransfer.Clipboard clipboard = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard();
                java.awt.datatransfer.DataFlavor flavor = java.awt.datatransfer.DataFlavor.stringFlavor;
                if (clipboard.isDataFlavorAvailable(flavor)) {
                    String clipboardText = (String) clipboard.getData(flavor);
                    jsonTextBox.setText(clipboardText);
                } else {
                    showErrorMessage("Clipboard Error", "No text found in clipboard.");
                }
            } catch (Exception e) {
                showErrorMessage("Clipboard Error", "Failed to read from clipboard: " + e.getMessage());
            }
        });

        Button saveButton = new Button("Save", () -> {
            String jsonContent = jsonTextBox.getText().trim();
            if (validateAndSaveCredentials(jsonContent)) {
                success[0] = true;
                window.close();
            }
        });

        Button cancelButton = new Button("Cancel", window::close);

        buttonPanel.addComponent(pasteButton);
        buttonPanel.addComponent(saveButton);
        buttonPanel.addComponent(cancelButton);
        panel.addComponent(buttonPanel);

        window.setComponent(panel);
        window.setHints(Arrays.asList(Window.Hint.CENTERED, Window.Hint.MODAL));

        textGUI.addWindowAndWait(window);
        return success[0];
    }

    private static boolean copyCredentialsFile(String sourceFilePath) {
        try {
            File sourceFile = new File(sourceFilePath);

            if (!sourceFile.getName().equals("credentials.json")) {
                MessageDialogButton result = new MessageDialogBuilder()
                        .setTitle("File Name Warning")
                        .setText("Selected file is not named 'credentials.json'.\n" +
                                "Continue anyway?")
                        .addButton(MessageDialogButton.Yes)
                        .addButton(MessageDialogButton.No)
                        .build()
                        .showDialog(textGUI);

                if (result == MessageDialogButton.No) {
                    return false;
                }
            }

            String jsonContent = Files.readString(sourceFile.toPath());
            if (!validateCredentialsJson(jsonContent)) {
                return false;
            }

            Path targetPath = createResourcesCredentialsPath();

            Files.copy(sourceFile.toPath(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            new MessageDialogBuilder()
                    .setTitle("Credentials Configured")
                    .setText("credentials.json has been successfully copied to:\n" +
                            targetPath.toString())
                    .addButton(MessageDialogButton.OK)
                    .build()
                    .showDialog(textGUI);

            log.info("Credentials file copied to: {}", targetPath);
            return true;

        } catch (Exception e) {
            log.error("Error copying credentials file: {}", e.getMessage());
            showErrorMessage("File Copy Error",
                    "Failed to copy credentials file: " + e.getMessage());
            return false;
        }
    }

    private static boolean validateAndSaveCredentials(String jsonContent) {
        if (jsonContent.isEmpty()) {
            showErrorMessage("Empty Content", "Please enter the JSON content.");
            return false;
        }

        if (!validateCredentialsJson(jsonContent)) {
            return false;
        }

        try {
            Path targetPath = createResourcesCredentialsPath();
            Files.writeString(targetPath, jsonContent);

            new MessageDialogBuilder()
                    .setTitle("Credentials Saved")
                    .setText("credentials.json has been created successfully at:\n" +
                            targetPath.toString())
                    .addButton(MessageDialogButton.OK)
                    .build()
                    .showDialog(textGUI);

            log.info("Credentials file created at: {}", targetPath);
            return true;

        } catch (Exception e) {
            log.error("Error saving credentials: {}", e.getMessage());
            showErrorMessage("Save Error",
                    "Failed to save credentials: " + e.getMessage());
            return false;
        }
    }

    private static boolean validateCredentialsJson(String jsonContent) {
        try {
            if (!jsonContent.trim().startsWith("{") || !jsonContent.trim().endsWith("}")) {
                showErrorMessage("Invalid JSON",
                        "The content doesn't appear to be valid JSON.");
                return false;
            }

            if (!jsonContent.contains("\"installed\"")) {
                showErrorMessage("Invalid Structure",
                        "The JSON must contain an 'installed' object.\n" +
                                "This should be a desktop application credential from Google Cloud Console.");
                return false;
            }

            String[] requiredFields = {
                    "client_id",
                    "client_secret",
                    "auth_uri",
                    "token_uri",
                    "project_id"
            };

            StringBuilder missingFields = new StringBuilder();
            for (String field : requiredFields) {
                if (!jsonContent.contains("\"" + field + "\"")) {
                    if (missingFields.length() > 0) {
                        missingFields.append(", ");
                    }
                    missingFields.append(field);
                }
            }

            if (missingFields.length() > 0) {
                MessageDialogButton result = new MessageDialogBuilder()
                        .setTitle("Missing Required Fields")
                        .setText("The following required fields are missing:\n" +
                                missingFields.toString() + "\n\n" +
                                "This may not be a valid OAuth2 desktop application credential.\n" +
                                "Continue anyway?")
                        .addButton(MessageDialogButton.Yes)
                        .addButton(MessageDialogButton.No)
                        .build()
                        .showDialog(textGUI);

                return result == MessageDialogButton.Yes;
            }

            if (!jsonContent.contains("redirect_uris")) {
                MessageDialogButton result = new MessageDialogBuilder()
                        .setTitle("Missing redirect_uris")
                        .setText("The credential file doesn't contain 'redirect_uris'.\n" +
                                "This is typically required for OAuth2 desktop applications.\n\n" +
                                "Continue anyway?")
                        .addButton(MessageDialogButton.Yes)
                        .addButton(MessageDialogButton.No)
                        .build()
                        .showDialog(textGUI);

                return result == MessageDialogButton.Yes;
            }

            return true;

        } catch (Exception e) {
            showErrorMessage("JSON Validation Error",
                    "Error validating JSON content: " + e.getMessage());
            return false;
        }
    }

    private static Path createResourcesCredentialsPath() throws IOException {
        String currentDir = System.getProperty("user.dir");
        Path resourcesDir = Paths.get(currentDir, "src", "main", "resources");

        Files.createDirectories(resourcesDir);

        return resourcesDir.resolve("credentials.json");
    }

    private static String generateRandomHex(int size) {
        SecureRandom secureRandom = new SecureRandom();
        StringBuilder hexString = new StringBuilder(16);
        for (int i = 0; i < size; i++) {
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
            return "keys";
        }

        String initialDir = new File("keys").getAbsolutePath();
        String selectedPath = null;

        try {
            DirectoryBrowserDialog browser = new DirectoryBrowserDialog(
                    "Select RSA Key Directory",
                    "Use keyboard to navigate and select a directory for RSA key storage:",
                    initialDir);

            selectedPath = browser.showDialog(textGUI);

            if (selectedPath == null) {
                showErrorMessage("Directory Selection Cancelled",
                        "No directory selected. Using default directory.");
                return "keys";
            }

            if (!isValidPath(selectedPath)) {
                showErrorMessage("Invalid Path",
                        "The path contains invalid characters.\n" +
                                "Please use simple paths with forward slashes.");
                return "keys";
            }

            return selectedPath;
        } catch (Exception e) {
            log.error("Error in RSA key directory dialog: {}", e.getMessage());
            showErrorMessage("Error", "Could not get key directory: " + e.getMessage() +
                    "\nUsing default directory instead.");
            return "keys";
        }
    }

    private static boolean isValidPath(String path) {
        return !path.contains("<") &&
                !path.contains(">") &&
                !path.contains("\"") &&
                !path.contains("|") &&
                !path.contains("?") &&
                !path.contains("*");
    }

    private static void generateRsaKeys(String directory) throws Exception {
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

        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(4096, new SecureRandom());
        KeyPair keyPair = keyGen.generateKeyPair();

        PKCS8EncodedKeySpec privateKeySpec = new PKCS8EncodedKeySpec(keyPair.getPrivate().getEncoded());
        Files.write(privateKeyFile.toPath(), privateKeySpec.getEncoded());
        setRestrictedPermissions(privateKeyFile);

        X509EncodedKeySpec publicKeySpec = new X509EncodedKeySpec(keyPair.getPublic().getEncoded());
        Files.write(publicKeyFile.toPath(), publicKeySpec.getEncoded());

        savePemFile(privateKeyPemFile, "PRIVATE KEY", keyPair.getPrivate().getEncoded());
        setRestrictedPermissions(privateKeyPemFile);
        savePemFile(publicKeyPemFile, "PUBLIC KEY", keyPair.getPublic().getEncoded());

        log.info("RSA key pair generated in: {}", keyDir.getAbsolutePath());

        new MessageDialogBuilder()
                .setTitle("RSA Keys Generated")
                .setText("RSA key pair successfully generated in:\n" + keyDir.getAbsolutePath())
                .addButton(MessageDialogButton.OK)
                .build()
                .showDialog(textGUI);
    }

    private static void setRestrictedPermissions(File file) {
        try {
            boolean result = file.setReadable(false, false) &&
                    file.setReadable(true, true) &&
                    file.setWritable(false, false) &&
                    file.setWritable(true, true);

            if (!result) {
                log.warn("Could not set restrictive permissions on: {}", file.getPath());
            }
        } catch (Exception e) {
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

    private static class PostgresCredentials {
        String username;
        String password;

        PostgresCredentials(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }
}
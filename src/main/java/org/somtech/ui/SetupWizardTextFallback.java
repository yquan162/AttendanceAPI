package org.somtech.ui;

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
import java.util.Base64;
import java.util.Scanner;

public class SetupWizardTextFallback {
    private static final Logger log = LoggerFactory.getLogger(SetupWizardTextFallback.class);
    private static ApplicationContext applicationContext;
    private static Scanner scanner;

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

    public static void setApplicationContext(ApplicationContext context) {
        applicationContext = context;
    }

    public static void runSetupIfNeeded() throws IOException {
        scanner = new Scanner(System.in);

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
            try {
                runSetupWizard(propertiesPath);
            } catch (Exception e) {
                log.error("Error during setup: {}", e.getMessage(), e);
                System.err.println("Setup Error: " + e.getMessage());
                System.err.println("Please check the logs for more details.");
            }
        } else if (!credentialsExists) {
            try {
                configureEmailCredentials();
                System.out.println("Gmail credentials have been configured successfully!");
                System.out.println("Gmail OAuth will be initialized when the application starts.");
            } catch (Exception e) {
                log.error("Error during credentials setup: {}", e.getMessage(), e);
                System.err.println("Credentials Setup Error: " + e.getMessage());
                System.err.println("Please check the logs for more details.");
            }
        }

        scanner.close();
    }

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

            if (emailService.isGmailInitialized()) {
                log.info("Gmail service already initialized");
                return;
            }

            initializeGmailWithConsole(emailService);

        } catch (Exception e) {
            log.error("Failed to initialize Gmail service: {}", e.getMessage());
        }
    }

    private static void initializeGmailWithConsole(EmailService emailService) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("\n=== Gmail Service Initialization ===");
        System.out.println("Would you like to initialize Gmail OAuth now?");
        System.out.println("This will open a browser window for Google authorization.");
        System.out.println("Email notifications will not work until this is completed.");
        System.out.println("You can skip this and initialize Gmail later.");
        System.out.print("Initialize Gmail OAuth? (y/n): ");

        String choice = scanner.nextLine().trim().toLowerCase();

        if (choice.equals("y") || choice.equals("yes")) {
            try {
                System.out.println("\n=== Gmail Authorization ===");
                System.out.println("A browser window will open for Google authorization.");
                System.out.println("Steps:");
                System.out.println("1. Complete the OAuth flow in your browser");
                System.out.println("2. Grant the requested permissions");
                System.out.println("3. Return here when authorization is complete");
                System.out.print("Press Enter to proceed...");
                scanner.nextLine();

                emailService.initializeConnection();

                System.out.println("\nGmail service has been successfully initialized!");
                System.out.println("Email notifications are now ready to use.");
                System.out.println("The application will remember this authorization.");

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

                System.err.println("\nFailed to initialize Gmail service:");
                System.err.println(errorMessage);
                System.err.println("Email notifications will not work until Gmail is successfully initialized.");
                System.err.println("You can retry this later from the application menu.");
            }
        } else {
            System.out.println("\nGmail initialization has been skipped.");
            System.out.println("Email notifications will not work until Gmail OAuth is completed.");
            System.out.println("You can initialize Gmail later through the application.");

            log.info("User chose to skip Gmail OAuth initialization");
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
                System.err.println("Failed to generate RSA keys: " + e.getMessage());
                System.err.println("The application will continue, but you will need to generate keys manually.");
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
        System.out.println("\n=== Initial System Setup ===");
        System.out.println("Welcome to the setup wizard!");
        System.out.println();
        System.out.println("This wizard will help you:");
        System.out.println("1. Create application.properties");
        System.out.println("2. Configure database connection");
        System.out.println("3. Set up RSA keys for JWT authentication");
        System.out.println("4. Configure Gmail OAuth2 credentials");
        System.out.println("5. Configure rate limiting and security features");
        System.out.println("6. Create default admin accounts");
        System.out.println();
        System.out.println("Gmail OAuth will be initialized after the application starts.");
        System.out.print("Press Enter to continue...");
        scanner.nextLine();
    }

    private static void showCompletionMessage() {
        System.out.println("\n=== Setup Complete ===");
        System.out.println("Initial setup completed successfully!");
        System.out.println();
        System.out.println("IMPORTANT SECURITY NOTES:");
        System.out.println("1. Change default admin passwords immediately");
        System.out.println("2. Keep the JWT RSA private key secure");
        System.out.println("3. Review database permissions");
        System.out.println("4. Adjust rate limiting settings if needed");
        System.out.println();
        System.out.println("Gmail OAuth will be initialized when the application starts.");
    }

    private static void configureEmailCredentials() {
        System.out.println("\n=== Email Service Configuration ===");
        System.out.println("Gmail OAuth2 service requires a credentials.json file.");
        System.out.println("This is required for the application to function.");
        System.out.println();
        System.out.println("Choose how to provide the credentials:");
        System.out.println("1. Select File");
        System.out.println("2. Enter JSON Text");
        System.out.println("3. Exit Application");

        while (true) {
            System.out.print("Enter choice (1-3): ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    if (selectCredentialsFile()) {
                        return;
                    }
                    break;
                case "2":
                    if (enterCredentialsManually()) {
                        return;
                    }
                    break;
                case "3":
                    log.error("User chose to exit without providing credentials");
                    System.exit(1);
                    break;
                default:
                    System.out.println("Invalid choice. Please enter 1, 2, or 3.");
            }
        }
    }

    private static boolean selectCredentialsFile() {
        System.out.println("\n=== Select credentials.json File ===");
        System.out.println("Enter the full path to your credentials.json file:");
        System.out.println("Example: C:\\Users\\YourName\\Downloads\\credentials.json");
        System.out.print("File path: ");

        String path = scanner.nextLine().trim();

        if (path.isEmpty()) {
            System.out.println("No path entered. Please try again.");
            return false;
        }

        File file = new File(path);
        if (!file.exists()) {
            System.out.println("File not found: " + path);
            return false;
        }

        if (!file.isFile()) {
            System.out.println("Path is not a file: " + path);
            return false;
        }

        return copyCredentialsFile(path);
    }

    private static boolean enterCredentialsManually() {
        System.out.println("\n=== Enter credentials.json ===");
        System.out.println("Enter your credentials.json content below:");
        System.out.println("(Copy the entire JSON from Google Cloud Console)");
        System.out.println("Enter 'END' on a new line when finished:");

        StringBuilder jsonContent = new StringBuilder();
        while (true) {
            String line = scanner.nextLine();
            if ("END".equals(line)) {
                break;
            }
            jsonContent.append(line).append('\n');
        }

        return validateAndSaveCredentials(jsonContent.toString().trim());
    }

    private static boolean copyCredentialsFile(String sourceFilePath) {
        try {
            File sourceFile = new File(sourceFilePath);

            if (!sourceFile.getName().equals("credentials.json")) {
                System.out.print("Selected file is not named 'credentials.json'. Continue anyway? (y/n): ");
                String response = scanner.nextLine().trim().toLowerCase();
                if (!response.equals("y") && !response.equals("yes")) {
                    return false;
                }
            }

            String jsonContent = Files.readString(sourceFile.toPath());
            if (!validateCredentialsJson(jsonContent)) {
                return false;
            }

            Path targetPath = createResourcesCredentialsPath();
            Files.copy(sourceFile.toPath(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            System.out.println("credentials.json has been successfully copied to:");
            System.out.println(targetPath.toString());

            log.info("Credentials file copied to: {}", targetPath);
            return true;

        } catch (Exception e) {
            log.error("Error copying credentials file: {}", e.getMessage());
            System.err.println("Failed to copy credentials file: " + e.getMessage());
            return false;
        }
    }

    private static boolean validateAndSaveCredentials(String jsonContent) {
        if (jsonContent.isEmpty()) {
            System.out.println("Empty content. Please enter the JSON content.");
            return false;
        }

        if (!validateCredentialsJson(jsonContent)) {
            return false;
        }

        try {
            Path targetPath = createResourcesCredentialsPath();
            Files.writeString(targetPath, jsonContent);

            System.out.println("credentials.json has been created successfully at:");
            System.out.println(targetPath.toString());

            log.info("Credentials file created at: {}", targetPath);
            return true;

        } catch (Exception e) {
            log.error("Error saving credentials: {}", e.getMessage());
            System.err.println("Failed to save credentials: " + e.getMessage());
            return false;
        }
    }

    private static boolean validateCredentialsJson(String jsonContent) {
        try {
            if (!jsonContent.trim().startsWith("{") || !jsonContent.trim().endsWith("}")) {
                System.out.println("The content doesn't appear to be valid JSON.");
                return false;
            }

            if (!jsonContent.contains("\"installed\"")) {
                System.out.println("The JSON must contain an 'installed' object.");
                System.out.println("This should be a desktop application credential from Google Cloud Console.");
                return false;
            }

            String[] requiredFields = {
                    "client_id", "client_secret", "auth_uri", "token_uri", "project_id"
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
                System.out.println("The following required fields are missing: " + missingFields.toString());
                System.out.println("This may not be a valid OAuth2 desktop application credential.");
                System.out.print("Continue anyway? (y/n): ");
                String response = scanner.nextLine().trim().toLowerCase();
                return response.equals("y") || response.equals("yes");
            }

            if (!jsonContent.contains("redirect_uris")) {
                System.out.println("The credential file doesn't contain 'redirect_uris'.");
                System.out.println("This is typically required for OAuth2 desktop applications.");
                System.out.print("Continue anyway? (y/n): ");
                String response = scanner.nextLine().trim().toLowerCase();
                return response.equals("y") || response.equals("yes");
            }

            return true;

        } catch (Exception e) {
            System.err.println("Error validating JSON content: " + e.getMessage());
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
        StringBuilder hexString = new StringBuilder();
        for (int i = 0; i < size; i++) {
            hexString.append(String.format("%x", secureRandom.nextInt(16)));
        }
        return hexString.toString();
    }

    private static PostgresCredentials getPostgresCredentials() {
        while (true) {
            System.out.println("\n=== PostgreSQL Configuration ===");
            System.out.print("Username: ");
            String username = scanner.nextLine().trim();

            System.out.print("Password: ");
            String password = scanner.nextLine().trim();

            try {
                DataSourceConfiguration.validateAndInitializeDatabase(username, password);
                System.out.println("Successfully connected to PostgreSQL!");
                return new PostgresCredentials(username, password);
            } catch (SQLException e) {
                System.err.println("Connection failed: " + e.getMessage());
                System.out.print("Try again? (y/n): ");
                String response = scanner.nextLine().trim().toLowerCase();

                if (!response.equals("y") && !response.equals("yes")) {
                    log.error("User aborted setup. Please retry setup or manually create application.properties");
                    System.exit(1);
                }
            }
        }
    }

    private static String getRsaKeyDirectory() {
        System.out.println("\n=== RSA Key Location ===");
        System.out.println("Would you like to specify a custom location for RSA key storage?");
        System.out.println("If you choose 'no', keys will be generated automatically in the");
        System.out.println("application directory under 'keys' folder.");
        System.out.print("Specify custom location? (y/n): ");

        String choice = scanner.nextLine().trim().toLowerCase();

        if (!choice.equals("y") && !choice.equals("yes")) {
            return "keys";
        }

        System.out.print("Enter directory path for RSA keys: ");
        String selectedPath = scanner.nextLine().trim();

        if (selectedPath.isEmpty()) {
            System.out.println("No path entered. Using default directory.");
            return "keys";
        }

        if (!isValidPath(selectedPath)) {
            System.out.println("The path contains invalid characters.");
            System.out.println("Please use simple paths. Using default directory instead.");
            return "keys";
        }

        return selectedPath;
    }

    private static boolean isValidPath(String path) {
        return !path.contains("<") && !path.contains(">") && !path.contains("\"") &&
                !path.contains("|") && !path.contains("?") && !path.contains("*");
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
        System.out.println("RSA key pair successfully generated in: " + keyDir.getAbsolutePath());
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
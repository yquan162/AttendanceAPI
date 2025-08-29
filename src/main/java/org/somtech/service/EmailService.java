package org.somtech.service;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.GmailScopes;
import com.google.api.services.gmail.model.Message;
import org.somtech.model.entity.Subtask;
import org.somtech.model.entity.SubtaskAssignee;
import org.somtech.model.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class EmailService {
    private static final Logger LOGGER = Logger.getLogger(EmailService.class.getName());

    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    private static final List<String> SCOPES = Collections.singletonList(GmailScopes.GMAIL_SEND);
    private static final String TOKENS_DIRECTORY_PATH = "tokens";
    private static final String APPLICATION_NAME = "Task Management System";

    private final TemplateEngine templateEngine;
    private Gmail gmailService;

    @Value("classpath:credentials.json")
    private Resource credentialsResource;

    public EmailService(TemplateEngine templateEngine) {
        this.templateEngine = templateEngine;
    }

    /**
     * Check if Gmail service is initialized without triggering initialization
     */
    public boolean isGmailInitialized() {
        return gmailService != null;
    }

    /**
     * Public method to initialize Gmail connection - can be called from GUI
     */
    public void initializeConnection() throws IOException, GeneralSecurityException {
        getGmailService(); // This will trigger OAuth flow if needed
        LOGGER.log(Level.INFO, "Gmail connection initialized and ready");
    }

    /**
     * FIXED METHOD - was causing StackOverflowError due to recursive calls
     */
    private Gmail getGmailService() throws IOException, GeneralSecurityException {
        if (gmailService == null) {  // Check INSTANCE VARIABLE, not method call
            initializeGmailService();
        }
        return gmailService;  // Return INSTANCE VARIABLE, not method call
    }

    private void initializeGmailService() throws IOException, GeneralSecurityException {
        final NetHttpTransport HTTP_TRANSPORT = GoogleNetHttpTransport.newTrustedTransport();

        InputStream credentialsStream = null;

        // First try classpath resource
        if (credentialsResource.exists()) {
            LOGGER.log(Level.INFO, "Found credentials in classpath");
            credentialsStream = credentialsResource.getInputStream();
        } else {
            // Fallback to filesystem path (for development when file was just created)
            String currentDir = System.getProperty("user.dir");
            Path credentialsPath = Paths.get(currentDir, "src", "main", "resources", "credentials.json");

            if (Files.exists(credentialsPath)) {
                LOGGER.log(Level.INFO, "Found credentials at filesystem path: " + credentialsPath);
                credentialsStream = Files.newInputStream(credentialsPath);
            } else {
                throw new IOException("credentials.json file not found. Please run setup wizard to configure Gmail OAuth2 credentials.");
            }
        }

        GoogleClientSecrets clientSecrets = GoogleClientSecrets.load(JSON_FACTORY, new InputStreamReader(credentialsStream));
        credentialsStream.close(); // Close the stream

        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                HTTP_TRANSPORT, JSON_FACTORY, clientSecrets, SCOPES)
                .setDataStoreFactory(new FileDataStoreFactory(new java.io.File(TOKENS_DIRECTORY_PATH)))
                .setAccessType("offline")
                .build();

        Credential credential = new AuthorizationCodeInstalledApp(
                flow,
                new LocalServerReceiver.Builder().setPort(8888).build()
        ).authorize("user");

        this.gmailService = new Gmail.Builder(HTTP_TRANSPORT, JSON_FACTORY, credential)
                .setApplicationName(APPLICATION_NAME)
                .build();

        LOGGER.log(Level.INFO, "Gmail service initialized successfully");
    }

    /**
     * Force Gmail initialization - useful for testing
     */
    public void forceInitializeGmail() throws IOException, GeneralSecurityException {
        this.gmailService = null; // Clear any existing service
        initializeConnection(); // Force re-initialization
    }

    public void refreshCredentials() {
        this.gmailService = null;
        LOGGER.log(Level.INFO, "Gmail service credentials cleared - will reinitialize on next use");
    }

    // ... [Keep all your existing email sending methods unchanged] ...

    public boolean sendTaskReminderEmail(Subtask subtask, String timeLeft) {
        try {
            Set<String> recipientEmails = collectRecipientEmails(subtask);

            LOGGER.log(Level.INFO, "=== EMAIL DEBUG ===");
            LOGGER.log(Level.INFO, "Task ID: " + subtask.getId());
            LOGGER.log(Level.INFO, "Task Title: " + subtask.getTitle());
            LOGGER.log(Level.INFO, "Collected recipient emails: " + recipientEmails);
            LOGGER.log(Level.INFO, "Number of recipients: " + recipientEmails.size());

            if (recipientEmails.isEmpty()) {
                LOGGER.log(Level.INFO, "No valid recipient emails for task: " + subtask.getId());
                return false;
            }

            String emailContent = createEmailContent(subtask, timeLeft, "");
            Message message = createEmailMessage(recipientEmails, subtask, timeLeft, emailContent);

            getGmailService().users().messages().send("me", message).execute();
            LOGGER.log(Level.INFO, "Sent reminder email for task: " + subtask.getId());

            return true;

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to send email reminder for task: " + subtask.getId(), e);
            return false;
        }
    }

    public boolean sendTaskReminderEmailToUsers(Subtask subtask, String timeLeft, Set<User> targetUsers) {
        try {
            Set<String> recipientEmails = new HashSet<>();

            for (User user : targetUsers) {
                if (user.getEmail() != null && !user.getEmail().isEmpty()) {
                    recipientEmails.add(user.getEmail());
                }
            }

            LOGGER.log(Level.INFO, "=== EMAIL DEBUG ===");
            LOGGER.log(Level.INFO, "Task ID: " + subtask.getId());
            LOGGER.log(Level.INFO, "Task Title: " + subtask.getTitle());
            LOGGER.log(Level.INFO, "Target users: " + targetUsers.stream().map(User::getUsername).toList());
            LOGGER.log(Level.INFO, "Collected recipient emails: " + recipientEmails);
            LOGGER.log(Level.INFO, "Number of recipients: " + recipientEmails.size());
            LOGGER.log(Level.INFO, "Time left: " + timeLeft);

            if (recipientEmails.isEmpty()) {
                LOGGER.log(Level.INFO, "No valid recipient emails for target users in task: " + subtask.getId());
                return false;
            }

            boolean isOverdue = timeLeft.startsWith("-");

            // Send individual personalized emails to each user
            for (User user : targetUsers) {
                if (user.getEmail() != null && !user.getEmail().isEmpty()) {
                    String emailContent;

                    if (isOverdue) {
                        String overdueTime = timeLeft.substring(1);
                        emailContent = createOverdueEmailContent(subtask, overdueTime, user.getEmail());
                        LOGGER.log(Level.INFO, "Creating overdue email for task: " + subtask.getId() + " overdue by: " + overdueTime);
                    } else {
                        emailContent = createEmailContent(subtask, timeLeft, user.getEmail());
                        LOGGER.log(Level.INFO, "Creating reminder email for task: " + subtask.getId() + " due in: " + timeLeft);
                    }

                    Set<String> singleRecipient = Set.of(user.getEmail());
                    Message message = createEmailMessage(singleRecipient, subtask, timeLeft, emailContent);

                    getGmailService().users().messages().send("me", message).execute();

                    String emailType = isOverdue ? "overdue" : "reminder";
                    LOGGER.log(Level.INFO, "Sent " + emailType + " email for task: " + subtask.getId() + " to: " + user.getEmail());
                }
            }

            String emailType = isOverdue ? "overdue" : "reminder";
            LOGGER.log(Level.INFO, "Completed sending " + emailType + " emails for task: " + subtask.getId() + " to users: " +
                    targetUsers.stream().map(User::getUsername).toList());

            return true;

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to send email reminder for task: " + subtask.getId(), e);
            return false;
        }
    }

    public boolean sendTaskCompletionEmail(Subtask subtask, User completedBy, LocalDateTime completedAt) {
        try {
            Set<String> recipientEmails = collectCompletionRecipientEmails(subtask, completedBy);

            LOGGER.log(Level.INFO, "=== COMPLETION EMAIL DEBUG ===");
            LOGGER.log(Level.INFO, "Task ID: " + subtask.getId());
            LOGGER.log(Level.INFO, "Task Title: " + subtask.getTitle());
            LOGGER.log(Level.INFO, "Completed by: " + completedBy.getUsername());
            LOGGER.log(Level.INFO, "Collected recipient emails: " + recipientEmails);
            LOGGER.log(Level.INFO, "Number of recipients: " + recipientEmails.size());

            if (recipientEmails.isEmpty()) {
                LOGGER.log(Level.INFO, "No valid recipient emails for task completion: " + subtask.getId());
                return false;
            }

            CompletionTiming timing = calculateCompletionTiming(subtask.getDueDate(), completedAt);

            for (String email : recipientEmails) {
                String emailContent = createCompletionEmailContent(subtask, completedBy, completedAt, timing, email);
                Message message = createCompletionEmailMessage(Set.of(email), subtask, emailContent);

                getGmailService().users().messages().send("me", message).execute();
                LOGGER.log(Level.INFO, "Sent completion email for task: " + subtask.getId() + " to: " + email);
            }

            LOGGER.log(Level.INFO, "Completed sending completion emails for task: " + subtask.getId());
            return true;

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to send completion email for task: " + subtask.getId(), e);
            return false;
        }
    }

    private CompletionTiming calculateCompletionTiming(LocalDateTime dueDate, LocalDateTime completedAt) {
        long minutesDifference = ChronoUnit.MINUTES.between(dueDate, completedAt);

        CompletionTiming timing = new CompletionTiming();

        if (minutesDifference < 0) {
            timing.completedEarly = true;
            timing.completedLate = false;
            timing.timeAhead = formatTimeLeft(Math.abs(minutesDifference));
        } else if (minutesDifference > 60) {
            timing.completedEarly = false;
            timing.completedLate = true;
            timing.timeLate = formatTimeLeft(minutesDifference);
        } else {
            timing.completedEarly = false;
            timing.completedLate = false;
        }

        return timing;
    }

    private Set<String> collectCompletionRecipientEmails(Subtask subtask, User completedBy) {
        Set<String> emails = new HashSet<>();

        Set<User> assignees = subtask.getAssignees();
        if (assignees != null) {
            assignees.forEach(assignee -> {
                addEmailIfValid(emails, assignee);
            });
        }

        addEmailIfValid(emails, subtask.getCreatedBy());

        LOGGER.log(Level.INFO, "Completion email recipients for task " + subtask.getId() + ": " + emails);
        return emails;
    }

    private Set<String> collectRecipientEmails(Subtask subtask) {
        Set<String> emails = new HashSet<>();
        List<SubtaskAssignee> assignees = subtask.getSubtaskAssignees();

        if (assignees != null) {
            assignees.forEach(assignee -> {
                addEmailIfValid(emails, assignee.getAssignee());
            });
        }

        return emails;
    }

    private void addEmailIfValid(Set<String> emails, User user) {
        if (user != null && user.getEmail() != null && !user.getEmail().isEmpty()) {
            emails.add(user.getEmail());
        }
    }

    private String createEmailContent(Subtask subtask, String timeLeft, String userEmail) {
        Context context = new Context();
        context.setVariable("task", subtask);
        context.setVariable("timeLeft", timeLeft);
        context.setVariable("userEmail", userEmail);
        return templateEngine.process("email/task-reminder", context);
    }

    private String createOverdueEmailContent(Subtask subtask, String timeLeft, String userEmail) {
        String timeFormatted = timeLeft.replace("-", "");
        Context context = new Context();
        context.setVariable("task", subtask);
        context.setVariable("timeLeft", timeFormatted);
        context.setVariable("userEmail", userEmail);
        context.setVariable("timeOverdue", timeFormatted);
        return templateEngine.process("email/overdue-task-reminder", context);
    }

    private String createCompletionEmailContent(Subtask subtask, User completedBy, LocalDateTime completedAt,
                                                CompletionTiming timing, String userEmail) {
        Context context = new Context();
        context.setVariable("task", subtask);
        context.setVariable("completedBy", completedBy);
        context.setVariable("completedAt", completedAt);
        context.setVariable("userEmail", userEmail);
        context.setVariable("completedEarly", timing.completedEarly);
        context.setVariable("completedLate", timing.completedLate);
        context.setVariable("timeAhead", timing.timeAhead);
        context.setVariable("timeLate", timing.timeLate);

        return templateEngine.process("email/task-completed-reminder", context);
    }

    private Message createEmailMessage(Set<String> recipients, Subtask subtask,
                                       String timeLeft, String emailContent) {
        try {
            Message message = new Message();
            if (timeLeft.charAt(0) == '-') {
                message.setRaw(com.google.api.client.util.Base64.encodeBase64URLSafeString(
                        createOverdueMimeMessage(recipients, subtask, timeLeft, emailContent)
                                .getBytes("utf-8")));
            } else {
                message.setRaw(com.google.api.client.util.Base64.encodeBase64URLSafeString(
                        createMimeMessage(recipients, subtask, timeLeft, emailContent)
                                .getBytes("utf-8")));
            }
            return message;
        } catch (Exception e) {
            throw new RuntimeException("Failed to create email message", e);
        }
    }

    private Message createCompletionEmailMessage(Set<String> recipients, Subtask subtask, String emailContent) {
        try {
            Message message = new Message();
            message.setRaw(com.google.api.client.util.Base64.encodeBase64URLSafeString(
                    createCompletionMimeMessage(recipients, subtask, emailContent)
                            .getBytes("utf-8")));
            return message;
        } catch (Exception e) {
            throw new RuntimeException("Failed to create completion email message", e);
        }
    }

    private String createMimeMessage(Set<String> recipients, Subtask subtask,
                                     String timeLeft, String emailContent) {
        String mimeMessage = "From: Task Management System <no-reply@tasksystem.com>\r\n" +
                "To: " + String.join(",", recipients) + "\r\n" +
                "Subject: Reminder: Task due in " + timeLeft + " - " + subtask.getTitle() + "\r\n" +
                "Content-Type: text/html; charset=utf-8\r\n\r\n" +
                emailContent;

        LOGGER.log(Level.INFO, "=== MIME MESSAGE DEBUG ===");
        LOGGER.log(Level.INFO, "Recipients set: " + recipients);
        LOGGER.log(Level.INFO, "MIME To field: " + String.join(",", recipients));
        LOGGER.log(Level.INFO, "Full MIME message: " + mimeMessage);

        return mimeMessage;
    }

    private String createOverdueMimeMessage(Set<String> recipients, Subtask subtask,
                                            String timeLeft, String emailContent) {
        String mimeMessage = "From: Task Management System <no-reply@tasksystem.com>\r\n" +
                "To: " + String.join(",", recipients) + "\r\n" +
                "Subject: Overdue: Task was due " + timeLeft.replace("-", "") + " ago" + " - " + subtask.getTitle() + "\r\n" +
                "Content-Type: text/html; charset=utf-8\r\n\r\n" +
                emailContent;

        LOGGER.log(Level.INFO, "=== MIME MESSAGE DEBUG ===");
        LOGGER.log(Level.INFO, "Recipients set: " + recipients);
        LOGGER.log(Level.INFO, "MIME To field: " + String.join(",", recipients));
        LOGGER.log(Level.INFO, "Full MIME message: " + mimeMessage);

        return mimeMessage;
    }

    private String createCompletionMimeMessage(Set<String> recipients, Subtask subtask, String emailContent) {
        String mimeMessage = "From: Task Management System <no-reply@tasksystem.com>\r\n" +
                "To: " + String.join(",", recipients) + "\r\n" +
                "Subject: Task Completed - " + subtask.getTitle() + "\r\n" +
                "Content-Type: text/html; charset=utf-8\r\n\r\n" +
                emailContent;

        LOGGER.log(Level.INFO, "=== COMPLETION MIME MESSAGE DEBUG ===");
        LOGGER.log(Level.INFO, "Recipients set: " + recipients);
        LOGGER.log(Level.INFO, "MIME To field: " + String.join(",", recipients));

        return mimeMessage;
    }

    private String formatTimeLeft(long totalMinutes) {
        if (totalMinutes == 0) {
            return "0 minutes";
        }

        long absoluteMinutes = Math.abs(totalMinutes);
        long days = absoluteMinutes / 1440;
        long hours = (absoluteMinutes % 1440) / 60;
        long minutes = absoluteMinutes % 60;

        StringBuilder timeLeft = new StringBuilder();

        if (days > 0) {
            timeLeft.append(days).append(" day").append(days > 1 ? "s" : "");
            if (hours > 0) {
                timeLeft.append(" ").append(hours).append(" hour").append(hours > 1 ? "s" : "");
            }
        } else if (hours > 0) {
            timeLeft.append(hours).append(" hour").append(hours > 1 ? "s" : "");
            if (minutes > 0) {
                timeLeft.append(" ").append(minutes).append(" minute").append(minutes > 1 ? "s" : "");
            }
        } else {
            timeLeft.append(minutes).append(" minute").append(minutes > 1 ? "s" : "");
        }

        return timeLeft.toString();
    }

    private static class CompletionTiming {
        boolean completedEarly = false;
        boolean completedLate = false;
        String timeAhead = "";
        String timeLate = "";
    }
}
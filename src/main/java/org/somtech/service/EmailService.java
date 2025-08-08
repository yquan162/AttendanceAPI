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

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.security.GeneralSecurityException;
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

    @PostConstruct
    public void init() throws IOException, GeneralSecurityException {
        final NetHttpTransport HTTP_TRANSPORT = GoogleNetHttpTransport.newTrustedTransport();

        // Load client secrets
        InputStream in = credentialsResource.getInputStream();
        GoogleClientSecrets clientSecrets = GoogleClientSecrets.load(JSON_FACTORY, new InputStreamReader(in));

        // Build flow and trigger user authorization request
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                HTTP_TRANSPORT, JSON_FACTORY, clientSecrets, SCOPES)
                .setDataStoreFactory(new FileDataStoreFactory(new java.io.File(TOKENS_DIRECTORY_PATH)))
                .setAccessType("offline")
                .build();

        // Authorize and create Gmail service instance
        Credential credential = new AuthorizationCodeInstalledApp(
                flow,
                new LocalServerReceiver.Builder().setPort(8888).build()
        ).authorize("user");

        this.gmailService = new Gmail.Builder(HTTP_TRANSPORT, JSON_FACTORY, credential)
                .setApplicationName(APPLICATION_NAME)
                .build();
    }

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

            this.gmailService.users().messages().send("me", message).execute();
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

                    this.gmailService.users().messages().send("me", message).execute();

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

    private Message createEmailMessage(Set<String> recipients, Subtask subtask,
                                       String timeLeft, String emailContent) {
        try {
            Message message = new Message();
            if (timeLeft.charAt(0) == '-') {
                message.setRaw(com.google.api.client.util.Base64.encodeBase64URLSafeString(
                        createOverdueMimeMessage(recipients, subtask, timeLeft, emailContent)
                                .getBytes("utf-8")));
            }
            else{
                message.setRaw(com.google.api.client.util.Base64.encodeBase64URLSafeString(
                        createMimeMessage(recipients, subtask, timeLeft, emailContent)
                                .getBytes("utf-8")));
            }
            return message;
        } catch (Exception e) {
            throw new RuntimeException("Failed to create email message", e);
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
}
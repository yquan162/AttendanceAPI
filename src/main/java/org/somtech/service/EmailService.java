package org.somtech.service;

import jakarta.mail.internet.MimeMessage;
import org.somtech.model.entity.Subtask;
import org.somtech.model.entity.SubtaskAssignee;
import org.somtech.model.entity.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class EmailService {
    private static final Logger LOGGER = Logger.getLogger(EmailService.class.getName());

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;

    @Autowired
    public EmailService(JavaMailSender mailSender, TemplateEngine templateEngine) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
    }

    public void sendTaskReminderEmail(Subtask subtask, String timeLeft) {
        try {
            List<SubtaskAssignee> assignees = subtask.getSubtaskAssignees();
            if (assignees == null || assignees.isEmpty()) {
                LOGGER.log(Level.INFO, "No assignees for task: " + subtask.getId());
                return;
            }

            Set<String> recipientEmails = new HashSet<>();

            for (SubtaskAssignee assignee : assignees) {
                User user = assignee.getAssignee();
                if (user != null && user.getEmail() != null && !user.getEmail().isEmpty()) {
                    recipientEmails.add(user.getEmail());
                }

                User assignedBy = assignee.getAssignedBy();
                if (assignedBy != null && assignedBy.getEmail() != null && !assignedBy.getEmail().isEmpty()) {
                    recipientEmails.add(assignedBy.getEmail());
                }
            }

            User creator = subtask.getCreatedBy();
            if (creator != null && creator.getEmail() != null && !creator.getEmail().isEmpty()) {
                recipientEmails.add(creator.getEmail());
            }

            if (recipientEmails.isEmpty()) {
                LOGGER.log(Level.INFO, "No valid recipient emails for task: " + subtask.getId());
                return;
            }

            String[] recipients = recipientEmails.toArray(new String[0]);

            Context context = new Context();
            context.setVariable("task", subtask);
            context.setVariable("timeLeft", timeLeft);

            String emailContent = templateEngine.process("email/task-reminder", context);

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(recipients);
            helper.setSubject("Reminder: Task due in " + timeLeft + " - " + subtask.getTitle());
            helper.setText(emailContent, true);

            mailSender.send(message);
            LOGGER.log(Level.INFO, "Sent reminder email for task: " + subtask.getId() + " due in " + timeLeft);

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to send email reminder for task: " + subtask.getId(), e);
        }
    }
}

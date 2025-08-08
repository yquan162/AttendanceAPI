package org.somtech.scheduler;

import org.somtech.model.entity.Subtask;
import org.somtech.model.entity.SubtaskReminder;
import org.somtech.model.entity.User;
import org.somtech.repository.SubtaskReminderRepository;
import org.somtech.repository.SubtaskRepository;
import org.somtech.service.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

@Component
public class ReminderScheduler {
    private static final Logger LOGGER = Logger.getLogger(ReminderScheduler.class.getName());

    private final SubtaskRepository subtaskRepository;
    private final SubtaskReminderRepository reminderRepository;
    private final EmailService emailService;

    @Autowired
    public ReminderScheduler(SubtaskRepository subtaskRepository,
                             SubtaskReminderRepository reminderRepository,
                             EmailService emailService) {
        this.subtaskRepository = subtaskRepository;
        this.reminderRepository = reminderRepository;
        this.emailService = emailService;
    }

    @Scheduled(cron = "0/5 * * * * ?")
    @Transactional
    public void checkAndSendReminders() {
        LOGGER.log(Level.INFO, "Running scheduled task reminder check");

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime maxLookAhead = now.plusHours(25);

        List<Subtask> upcomingTasks = subtaskRepository.findTasksDueBetween(now, maxLookAhead);

        for (Subtask task : upcomingTasks) {
            LocalDateTime dueDate = task.getDueDate();
            long minutesDifference = ChronoUnit.MINUTES.between(now, dueDate);

            // Get current assignees
            Set<User> currentAssignees = task.getAssignees();
            Set<Long> currentAssigneeIds = currentAssignees.stream()
                    .map(User::getId)
                    .collect(Collectors.toSet());

            // One day reminder (1440 minutes or less)
            if (minutesDifference <= 1440) {
                sendReminderToNewAssignees(task, currentAssignees, currentAssigneeIds,
                        SubtaskReminder.ReminderType.ONE_DAY, "1 day or less");
            }

            // Six hours reminder (360 minutes or less)
            if (minutesDifference <= 360) {
                sendReminderToNewAssignees(task, currentAssignees, currentAssigneeIds,
                        SubtaskReminder.ReminderType.SIX_HOURS, "6 hours or less");
            }

            // One hour reminder (60 minutes or less)
            if (minutesDifference <= 60) {
                sendReminderToNewAssignees(task, currentAssignees, currentAssigneeIds,
                        SubtaskReminder.ReminderType.ONE_HOUR, "1 hour or less");
            }
        }
    }

    private void sendReminderToNewAssignees(Subtask task, Set<User> currentAssignees,
                                            Set<Long> currentAssigneeIds,
                                            SubtaskReminder.ReminderType reminderType,
                                            String timeLeft) {

        // Find users who haven't received this reminder yet
        Set<Long> usersWithReminder = reminderRepository.findUserIdsWithReminder(task.getId(), reminderType);

        Set<User> newAssignees = currentAssignees.stream()
                .filter(user -> !usersWithReminder.contains(user.getId()))
                .collect(Collectors.toSet());

        if (!newAssignees.isEmpty()) {
            LOGGER.log(Level.INFO, "Sending " + reminderType + " reminder to new assignees for task " + task.getId() +
                    ": " + newAssignees.stream().map(User::getUsername).toList());

            boolean emailSent = emailService.sendTaskReminderEmailToUsers(task, timeLeft, newAssignees);

            if (emailSent) {
                // Save reminder record for each user who received the email
                for (User user : newAssignees) {
                    reminderRepository.save(new SubtaskReminder(task, user, reminderType));
                }
                LOGGER.log(Level.INFO, "Saved " + reminderType + " reminder records for " + newAssignees.size() +
                        " new assignees on task: " + task.getId());
            } else {
                LOGGER.log(Level.WARNING, "Failed to send " + reminderType + " reminder to new assignees for task: " +
                        task.getId() + " - not saving reminder records");
            }
        } else {
            LOGGER.log(Level.INFO, "No new assignees need " + reminderType + " reminder for task: " + task.getId());
        }
    }


}

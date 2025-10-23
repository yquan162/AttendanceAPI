package org.somtech.scheduler;

import org.somtech.model.entity.Subtask;
import org.somtech.model.entity.SubtaskReminder;
import org.somtech.model.entity.User;
import org.somtech.model.enumerated.SubtaskStatus;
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

    @Scheduled(cron = "0 0/30 * * * ?")
    @Transactional
    public void checkAndSendReminders() {
        LOGGER.log(Level.INFO, "Running scheduled task reminder check");

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime maxLookAhead = now.plusHours(49);
        LocalDateTime minLookBack = now.minusHours(12);

        List<Subtask> upcomingTasks = subtaskRepository.findTasksDueBetween(minLookBack, maxLookAhead);

        for (Subtask task : upcomingTasks) {
            if(task.getStatus() == SubtaskStatus.DONE){
                LOGGER.log(Level.INFO, "Task with id " + task.getId() + " is marked done");
            }
            else{
                LocalDateTime dueDate = task.getDueDate();
                long minutesDifference = ChronoUnit.MINUTES.between(now, dueDate);

                // Get current assignees
                Set<User> currentAssignees = task.getAssignees();
                Set<Long> currentAssigneeIds = currentAssignees.stream()
                        .map(User::getId)
                        .collect(Collectors.toSet());

                String timeLeft = formatTimeLeft(minutesDifference);

                if (minutesDifference < -60) {
                    // Overdue by more than an hour
                    sendReminderToNewAssignees(task, currentAssignees, currentAssigneeIds,
                            SubtaskReminder.ReminderType.OVERDUE, timeLeft);
                } else if (minutesDifference <= 0) {
                    // Due now or overdue by less than an hour
                    sendReminderToNewAssignees(task, currentAssignees, currentAssigneeIds,
                            SubtaskReminder.ReminderType.DUE, timeLeft);
                } else if (minutesDifference <= 60) {
                    // One hour reminder (1-60 minutes remaining)
                    sendReminderToNewAssignees(task, currentAssignees, currentAssigneeIds,
                            SubtaskReminder.ReminderType.ONE_HOUR, timeLeft);
                } else if (minutesDifference <= 360) {
                    // Six hours reminder (61-360 minutes remaining)
                    sendReminderToNewAssignees(task, currentAssignees, currentAssigneeIds,
                            SubtaskReminder.ReminderType.SIX_HOURS, timeLeft);
                } else if (minutesDifference <= 1440) {
                    // One day reminder (361-1440 minutes remaining)
                    sendReminderToNewAssignees(task, currentAssignees, currentAssigneeIds,
                            SubtaskReminder.ReminderType.ONE_DAY, timeLeft);
                } else if (minutesDifference <= 2880) {
                    // Two days reminder (1441-2880 minutes remaining)
                    sendReminderToNewAssignees(task, currentAssignees, currentAssigneeIds,
                            SubtaskReminder.ReminderType.TWO_DAY, timeLeft);
                }
            }
        }
    }

    //@Scheduled(cron = "0 0/30 * * * ?") run when fixed
    @Transactional
    public void checkAndSendCompletionEmails() {
        LOGGER.log(Level.INFO, "Running scheduled task completion email check");

        // Find completed tasks that haven't had completion emails sent
        List<Subtask> completedTasksWithoutEmails = subtaskRepository.findCompletedTasksWithoutCompletionEmails();

        for (Subtask task : completedTasksWithoutEmails) {
            if (task.getStatus() == SubtaskStatus.DONE) {
                LOGGER.log(Level.INFO, "Sending completion email for task: " + task.getId());

                // Get the user who completed the task (using task creator as fallback since we don't track who completed it)
                User completedBy = task.getCreatedBy(); // You may want to add a completedBy field to Subtask later
                LocalDateTime completedAt = LocalDateTime.now(ZoneOffset.UTC); // Using current time as fallback

                boolean emailSent = emailService.sendTaskCompletionEmail(task, completedBy, completedAt);

                if (emailSent) {
                    // Save completion reminder record to avoid sending duplicates
                    reminderRepository.save(new SubtaskReminder(task, completedBy,
                            SubtaskReminder.ReminderType.COMPLETE));
                    LOGGER.log(Level.INFO, "Saved completion reminder record for task: " + task.getId());
                } else {
                    LOGGER.log(Level.WARNING, "Failed to send completion email for task: " + task.getId());
                }
            }
        }
    }
    private String formatTimeLeft(long totalMinutes) {
        if (totalMinutes == 0) {
            return "due now";
        }

        boolean isOverdue = totalMinutes < 0;
        long absoluteMinutes = Math.abs(totalMinutes);

        long days = absoluteMinutes / 1440;
        long hours = (absoluteMinutes % 1440) / 60;
        long minutes = absoluteMinutes % 60;

        StringBuilder timeLeft = new StringBuilder();

        if (isOverdue) {
            timeLeft.append("-");
        }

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

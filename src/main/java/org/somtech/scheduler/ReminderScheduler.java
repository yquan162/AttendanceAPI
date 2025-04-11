package org.somtech.scheduler;

import org.somtech.model.entity.Subtask;
import org.somtech.model.entity.SubtaskReminder;
import org.somtech.repository.SubtaskReminderRepository;
import org.somtech.repository.SubtaskRepository;
import org.somtech.service.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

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

    @Scheduled(cron = "0/30 * * * * ?")
    @Transactional
    public void checkAndSendReminders() {
        LOGGER.log(Level.INFO, "Running scheduled task reminder check");

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime maxLookAhead = now.plus(25, ChronoUnit.HOURS);

        List<Subtask> upcomingTasks = subtaskRepository.findTasksDueBetween(now, maxLookAhead);

        for (Subtask task : upcomingTasks) {
            LocalDateTime dueDate = task.getDueDate();

            long minutesDifference = ChronoUnit.MINUTES.between(now, dueDate);

            if (minutesDifference <= 1440 && minutesDifference > 1380) {
                if (!reminderRepository.hasReminderBeenSent(task.getId(), SubtaskReminder.ReminderType.ONE_DAY)) {
                    emailService.sendTaskReminderEmail(task, "1 day");
                    reminderRepository.save(new SubtaskReminder(task, SubtaskReminder.ReminderType.ONE_DAY));
                }
            }

            if (minutesDifference <= 360 && minutesDifference > 330) {
                if (!reminderRepository.hasReminderBeenSent(task.getId(), SubtaskReminder.ReminderType.SIX_HOURS)) {
                    emailService.sendTaskReminderEmail(task, "6 hours");
                    reminderRepository.save(new SubtaskReminder(task, SubtaskReminder.ReminderType.SIX_HOURS));
                }
            }

            if (minutesDifference <= 60 && minutesDifference > 45) {
                if (!reminderRepository.hasReminderBeenSent(task.getId(), SubtaskReminder.ReminderType.ONE_HOUR)) {
                    emailService.sendTaskReminderEmail(task, "1 hour");
                    reminderRepository.save(new SubtaskReminder(task, SubtaskReminder.ReminderType.ONE_HOUR));
                }
            }
        }
    }
}

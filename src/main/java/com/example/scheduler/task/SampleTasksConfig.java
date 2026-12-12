package com.example.scheduler.task;

import com.example.scheduler.model.EmailJobData;
import com.example.scheduler.model.OrderJobData;
import com.github.kagkarlsson.scheduler.task.FailureHandler;
import com.github.kagkarlsson.scheduler.task.helper.OneTimeTask;
import com.github.kagkarlsson.scheduler.task.helper.RecurringTask;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import com.github.kagkarlsson.scheduler.task.schedule.FixedDelay;
import com.github.kagkarlsson.scheduler.task.schedule.Schedules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.time.Instant;

@Configuration
public class SampleTasksConfig {

    private static final Logger log = LoggerFactory.getLogger(SampleTasksConfig.class);

    public static final String HEARTBEAT_TASK = "heartbeat-report-task";
    public static final String CRON_CLEANUP_TASK = "cron-cleanup-task";
    public static final String SEND_EMAIL_TASK = "send-email-task";
    public static final String ORDER_PROCESSING_TASK = "order-processing-task";

    /**
     * Recurring task running every 30 seconds using FixedDelay.
     * Automatically scheduled by db-scheduler-spring-boot-starter on startup.
     */
    @Bean
    public RecurringTask<Void> heartbeatReportTask() {
        return Tasks.recurring(HEARTBEAT_TASK, FixedDelay.ofSeconds(30))
                .execute((taskInstance, executionContext) -> {
                    log.info("[{}] Running periodic system heartbeat check at {}",
                            taskInstance.getTaskAndInstance(), Instant.now());
                });
    }

    /**
     * Recurring task using a 6-field Cron schedule (every 2 minutes).
     */
    @Bean
    public RecurringTask<Void> cronCleanupTask() {
        return Tasks.recurring(CRON_CLEANUP_TASK, Schedules.cron("0 */2 * * * *"))
                .execute((taskInstance, executionContext) -> {
                    log.info("[{}] Running scheduled cleanup job (consecutiveFailures={})",
                            taskInstance.getTaskAndInstance(),
                            executionContext.getExecution().consecutiveFailures);
                });
    }

    /**
     * One-time task with payload (EmailJobData).
     * Retries up to 3 times with a 10-second delay if an exception is thrown.
     */
    @Bean
    public OneTimeTask<EmailJobData> sendEmailTask() {
        return Tasks.oneTime(SEND_EMAIL_TASK, EmailJobData.class)
                .onFailure(new FailureHandler.MaxRetriesFailureHandler<>(
                        3,
                        new FailureHandler.OnFailureRetryLater<>(Duration.ofSeconds(10))
                ))
                .execute((taskInstance, executionContext) -> {
                    EmailJobData data = taskInstance.getData();
                    int attempt = executionContext.getExecution().consecutiveFailures + 1;
                    log.info("[{}] Attempt #{} - Sending email to={} subject='{}'",
                            taskInstance.getTaskAndInstance(), attempt, data.recipient(), data.subject());

                    if (data.simulateFailure()) {
                        throw new IllegalStateException(
                                "Simulated SMTP error when sending email to " + data.recipient());
                    }

                    log.info("[{}] Email sent successfully to {}",
                            taskInstance.getTaskAndInstance(), data.recipient());
                });
    }

    /**
     * One-time task for processing customer orders with custom payload.
     */
    @Bean
    public OneTimeTask<OrderJobData> orderProcessingTask() {
        return Tasks.oneTime(ORDER_PROCESSING_TASK, OrderJobData.class)
                .execute((taskInstance, executionContext) -> {
                    OrderJobData order = taskInstance.getData();
                    log.info("[{}] Processing orderId={} for customer='{}' amount={}",
                            taskInstance.getTaskAndInstance(),
                            order.orderId(),
                            order.customerName(),
                            order.amount());
                });
    }
}

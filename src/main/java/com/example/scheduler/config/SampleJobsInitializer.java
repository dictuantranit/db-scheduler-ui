package com.example.scheduler.config;

import com.example.scheduler.model.EmailJobData;
import com.example.scheduler.model.OrderJobData;
import com.github.kagkarlsson.scheduler.SchedulerClient;
import com.github.kagkarlsson.scheduler.task.helper.OneTimeTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Seeds a few sample one-time jobs at startup so the db-scheduler-ui dashboard
 * immediately displays upcoming, completed, and history records.
 */
@Component
public class SampleJobsInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleJobsInitializer.class);

    private final SchedulerClient schedulerClient;
    private final OneTimeTask<EmailJobData> sendEmailTask;
    private final OneTimeTask<OrderJobData> orderProcessingTask;

    public SampleJobsInitializer(
            SchedulerClient schedulerClient,
            OneTimeTask<EmailJobData> sendEmailTask,
            OneTimeTask<OrderJobData> orderProcessingTask) {
        this.schedulerClient = schedulerClient;
        this.sendEmailTask = sendEmailTask;
        this.orderProcessingTask = orderProcessingTask;
    }

    @Override
    public void run(ApplicationArguments args) {
        Instant now = Instant.now();

        schedulerClient.scheduleIfNotExists(
                sendEmailTask.instance(
                        "welcome-email-001",
                        new EmailJobData(
                                "alice@example.com",
                                "Welcome to db-scheduler",
                                "Your sample one-time email job executed successfully!",
                                false)),
                now.plusSeconds(5));

        schedulerClient.scheduleIfNotExists(
                orderProcessingTask.instance(
                        "order-1001",
                        new OrderJobData("ORD-1001", "Nguyen Van A", new BigDecimal("250000"))),
                now.plusSeconds(12));

        schedulerClient.scheduleIfNotExists(
                orderProcessingTask.instance(
                        "order-1002-future",
                        new OrderJobData("ORD-1002", "Tran Thi B", new BigDecimal("990000"))),
                now.plusSeconds(600));

        log.info("Seeded sample one-time jobs. Open http://localhost:8080/db-scheduler to manage them.");
    }
}

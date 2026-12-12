package com.example.scheduler;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DbSchedulerUiSampleApplicationTests {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void uiAndScheduledJobsWorkEndToEnd() throws InterruptedException {
        // 1. Verify db-scheduler-ui page is served
        ResponseEntity<String> uiResponse = restTemplate.getForEntity("/db-scheduler", String.class);
        assertThat(uiResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(uiResponse.getBody()).contains("html");

        // 2. Schedule an immediate email job via custom REST API
        Map<String, Object> request = Map.of(
                "instanceId", "test-email-001",
                "recipient", "test@example.com",
                "subject", "Integration Test",
                "body", "Testing db-scheduler + db-scheduler-ui",
                "delaySeconds", 0,
                "simulateFailure", false
        );

        ResponseEntity<Map> createResponse = restTemplate.postForEntity("/api/jobs/email", request, Map.class);
        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // 3. Wait up to 10 seconds for the job to execute and be logged in scheduled_execution_logs
        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        Integer loggedCount = 0;
        while (Instant.now().isBefore(deadline)) {
            loggedCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM scheduled_execution_logs WHERE task_name = 'send-email-task' AND task_instance = 'test-email-001' AND succeeded = TRUE",
                    Integer.class);
            if (loggedCount != null && loggedCount > 0) {
                break;
            }
            Thread.sleep(300);
        }

        assertThat(loggedCount)
                .as("Execution log should be persisted in scheduled_execution_logs by db-scheduler-ui")
                .isGreaterThan(0);

        // 4. Verify custom GET /api/jobs endpoint works
        ResponseEntity<String> jobsResponse = restTemplate.getForEntity("/api/jobs", String.class);
        assertThat(jobsResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        // 5. Verify db-scheduler-ui API endpoints return OK
        ResponseEntity<String> uiTasksApi = restTemplate.getForEntity("/db-scheduler-api/tasks/all", String.class);
        assertThat(uiTasksApi.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> uiLogsApi = restTemplate.getForEntity("/db-scheduler-api/logs/all", String.class);
        assertThat(uiLogsApi.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void failedJobLogsExceptionStacktrace() throws InterruptedException {
        Map<String, Object> request = Map.of(
                "instanceId", "test-email-fail-001",
                "recipient", "fail@example.com",
                "subject", "Failure Test",
                "body", "Should throw simulated SMTP error",
                "delaySeconds", 0,
                "simulateFailure", true
        );

        ResponseEntity<Map> createResponse = restTemplate.postForEntity("/api/jobs/email", request, Map.class);
        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        Integer failedLoggedCount = 0;
        while (Instant.now().isBefore(deadline)) {
            failedLoggedCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM scheduled_execution_logs " +
                            "WHERE task_name = 'send-email-task' " +
                            "AND task_instance = 'test-email-fail-001' " +
                            "AND succeeded = FALSE " +
                            "AND exception_class IS NOT NULL " +
                            "AND exception_stacktrace IS NOT NULL",
                    Integer.class);
            if (failedLoggedCount != null && failedLoggedCount > 0) {
                break;
            }
            Thread.sleep(300);
        }

        assertThat(failedLoggedCount)
                .as("Failed execution with stacktrace should be persisted in scheduled_execution_logs")
                .isGreaterThan(0);
    }
}

package com.example.scheduler.web;

import com.example.scheduler.model.EmailJobData;
import com.example.scheduler.model.OrderJobData;
import com.github.kagkarlsson.scheduler.ScheduledExecution;
import com.github.kagkarlsson.scheduler.ScheduledExecutionsFilter;
import com.github.kagkarlsson.scheduler.SchedulerClient;
import com.github.kagkarlsson.scheduler.task.TaskInstanceId;
import com.github.kagkarlsson.scheduler.task.helper.OneTimeTask;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/jobs")
public class JobManagementController {

    private final SchedulerClient schedulerClient;
    private final OneTimeTask<EmailJobData> sendEmailTask;
    private final OneTimeTask<OrderJobData> orderProcessingTask;

    public JobManagementController(
            SchedulerClient schedulerClient,
            OneTimeTask<EmailJobData> sendEmailTask,
            OneTimeTask<OrderJobData> orderProcessingTask) {
        this.schedulerClient = schedulerClient;
        this.sendEmailTask = sendEmailTask;
        this.orderProcessingTask = orderProcessingTask;
    }

    @GetMapping
    public List<ScheduledJobView> listScheduledJobs() {
        return schedulerClient.getScheduledExecutions(ScheduledExecutionsFilter.all())
                .stream()
                .map(ScheduledJobView::from)
                .toList();
    }

    @PostMapping("/email")
    public ResponseEntity<ScheduledJobResponse> scheduleEmailJob(@Valid @RequestBody ScheduleEmailRequest request) {
        String instanceId = (request.instanceId() == null || request.instanceId().isBlank())
                ? "email-" + UUID.randomUUID().toString().substring(0, 8)
                : request.instanceId();
        Instant executionTime = Instant.now().plusSeconds(request.delaySeconds());

        EmailJobData data = new EmailJobData(
                request.recipient(),
                request.subject(),
                request.body(),
                request.simulateFailure());

        schedulerClient.schedule(sendEmailTask.instance(instanceId, data), executionTime);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ScheduledJobResponse(sendEmailTask.getName(), instanceId, executionTime));
    }

    @PostMapping("/order")
    public ResponseEntity<ScheduledJobResponse> scheduleOrderJob(@Valid @RequestBody ScheduleOrderRequest request) {
        String instanceId = "order-" + request.orderId();
        Instant executionTime = Instant.now().plusSeconds(request.delaySeconds());

        OrderJobData data = new OrderJobData(
                request.orderId(),
                request.customerName(),
                request.amount());

        schedulerClient.schedule(orderProcessingTask.instance(instanceId, data), executionTime);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ScheduledJobResponse(orderProcessingTask.getName(), instanceId, executionTime));
    }

    @PostMapping("/{taskName}/{instanceId}/reschedule")
    public ResponseEntity<ScheduledJobResponse> rescheduleJob(
            @PathVariable String taskName,
            @PathVariable String instanceId,
            @RequestParam(defaultValue = "0") @Min(0) long delaySeconds) {
        Instant newExecutionTime = Instant.now().plusSeconds(delaySeconds);
        schedulerClient.reschedule(TaskInstanceId.of(taskName, instanceId), newExecutionTime);
        return ResponseEntity.ok(new ScheduledJobResponse(taskName, instanceId, newExecutionTime));
    }

    @DeleteMapping("/{taskName}/{instanceId}")
    public ResponseEntity<Void> cancelJob(
            @PathVariable String taskName,
            @PathVariable String instanceId) {
        schedulerClient.cancel(TaskInstanceId.of(taskName, instanceId));
        return ResponseEntity.noContent().build();
    }

    public record ScheduleEmailRequest(
            String instanceId,
            @NotBlank String recipient,
            @NotBlank String subject,
            @NotBlank String body,
            @Min(0) long delaySeconds,
            boolean simulateFailure
    ) {
    }

    public record ScheduleOrderRequest(
            @NotBlank String orderId,
            @NotBlank String customerName,
            @NotNull @Positive BigDecimal amount,
            @Min(0) long delaySeconds
    ) {
    }

    public record ScheduledJobResponse(
            String taskName,
            String instanceId,
            Instant executionTime
    ) {
    }

    public record ScheduledJobView(
            String taskName,
            String instanceId,
            Instant executionTime,
            boolean picked,
            String pickedBy,
            int consecutiveFailures,
            Object data
    ) {
        static ScheduledJobView from(ScheduledExecution<Object> execution) {
            return new ScheduledJobView(
                    execution.getTaskInstance().getTaskName(),
                    execution.getTaskInstance().getId(),
                    execution.getExecutionTime(),
                    execution.isPicked(),
                    execution.getPickedBy(),
                    execution.getConsecutiveFailures(),
                    execution.getData());
        }
    }
}

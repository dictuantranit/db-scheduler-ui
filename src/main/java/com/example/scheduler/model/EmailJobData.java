package com.example.scheduler.model;

import java.io.Serial;
import java.io.Serializable;

public record EmailJobData(
        String recipient,
        String subject,
        String body,
        boolean simulateFailure
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}

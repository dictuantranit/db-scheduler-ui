package com.example.scheduler.model;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

public record OrderJobData(
        String orderId,
        String customerName,
        BigDecimal amount
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}

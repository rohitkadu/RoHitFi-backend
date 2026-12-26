package com.rohitfi.loan.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
public class EmiBatchResult {
    private LocalDate processingDate;
    private int dueCount;
    private int paidCount;
    private int failedCount;
    private int skippedCount;
}

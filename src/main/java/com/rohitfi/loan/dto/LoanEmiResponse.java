package com.rohitfi.loan.dto;

import com.rohitfi.loan.entity.LoanEmi.EmiStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
public class LoanEmiResponse {
    private Long id;
    private Integer emiNo;
    private LocalDate dueDate;
    private BigDecimal emiAmount;
    private EmiStatus status;
}

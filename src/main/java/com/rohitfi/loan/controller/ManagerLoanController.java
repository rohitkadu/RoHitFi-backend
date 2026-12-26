package com.rohitfi.loan.controller;

import com.rohitfi.loan.dto.LoanResponse;
import com.rohitfi.loan.service.LoanService;
import java.security.Principal;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/manager/loans")
@RequiredArgsConstructor
@Tag(name = "Loans (Manager)", description = "Approve and disburse loans")
@SecurityRequirement(name = "bearerAuth")
public class ManagerLoanController {

    private final LoanService loanService;

    @GetMapping("/queue")
    @Operation(summary = "List pending and approved loans awaiting manager action")
    public ResponseEntity<List<LoanResponse>> getLoanQueue() {
        return ResponseEntity.ok(loanService.getPendingLoans());
    }

    @PutMapping("/{loanId}/approve")
    @Operation(summary = "Approve a pending loan application")
    public ResponseEntity<LoanResponse> approveLoan(
            @PathVariable Long loanId,
            Principal principal) {
        return ResponseEntity.ok(loanService.approveLoan(loanId, principal.getName()));
    }

    @PutMapping("/{loanId}/disburse")
    @Operation(summary = "Disburse an approved loan to the customer's destination account")
    public ResponseEntity<LoanResponse> disburseLoan(
            @PathVariable Long loanId,
            Principal principal) {
        return ResponseEntity.ok(loanService.disburseApprovedLoan(loanId, principal.getName()));
    }

    @PutMapping("/{loanId}/reject")
    @Operation(summary = "Reject a pending loan application")
    public ResponseEntity<LoanResponse> rejectLoan(
            @PathVariable Long loanId,
            @RequestParam(required = false, defaultValue = "Application rejected") String remark,
            Principal principal) {
        return ResponseEntity.ok(loanService.rejectLoan(loanId, principal.getName(), remark));
    }
}
package com.rohitfi.loan.service;

import com.rohitfi.account.entity.Account;
import com.rohitfi.account.repository.AccountRepository;
import com.rohitfi.audit.document.AuditLog;
import com.rohitfi.audit.repository.AuditLogRepository;
import com.rohitfi.auth.entity.User;
import com.rohitfi.auth.repository.UserRepository;
import com.rohitfi.common.exception.ResourceNotFoundException;
import com.rohitfi.customer.entity.Customer;
import com.rohitfi.customer.repository.CustomerRepository;
import com.rohitfi.loan.dto.LoanApplyRequest;
import com.rohitfi.loan.dto.LoanResponse;
import com.rohitfi.loan.dto.LoanEmiResponse;
import com.rohitfi.loan.entity.Loan;
import com.rohitfi.loan.entity.LoanEmi;
import com.rohitfi.loan.repository.LoanEmiRepository;
import com.rohitfi.loan.repository.LoanRepository;
import com.rohitfi.notification.service.EmailService;
import com.rohitfi.kyc.document.KycDocument;
import com.rohitfi.kyc.repository.KycRepository;
import com.rohitfi.transaction.entity.Transaction;
import com.rohitfi.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoanService {

    private final LoanRepository loanRepository;
    private final LoanEmiRepository loanEmiRepository;
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final AuditLogRepository auditLogRepository;
    private final EmailService emailService;
    private final KycRepository kycRepository;

    @Transactional
    public LoanResponse applyForLoan(String mobile, LoanApplyRequest request) {
        User user = userRepository.findByMobile(mobile)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Customer customer = customerRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        KycDocument kyc = kycRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new IllegalStateException("KYC verification is required before applying for a loan"));
        if (kyc.getStatus() != KycDocument.KycStatus.VERIFIED) {
            throw new IllegalStateException("Loan applications require verified KYC");
        }

        // Verify account belongs to customer
        Account account = accountRepository.findById(request.getDestinationAccountId())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        if (!account.getCustomerId().equals(customer.getId())) {
            throw new RuntimeException("Destination account does not belong to you");
        }
        if (account.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new IllegalStateException("Loan destination account must be active");
        }

        // Simple rules engine for interest rates
        BigDecimal interestRate = switch (request.getType()) {
            case HOME -> new BigDecimal("8.5");
            case VEHICLE -> new BigDecimal("9.2");
            case EDUCATION -> new BigDecimal("10.5");
            case PERSONAL -> new BigDecimal("14.5");
        };

        BigDecimal emiAmount = calculateEmi(request.getAmount(), interestRate, request.getTenureMonths());

        Loan loan = Loan.builder()
                .customerId(customer.getId())
                .destinationAccountId(account.getId())
                .type(request.getType())
                .amount(request.getAmount())
                .tenureMonths(request.getTenureMonths())
                .interestRate(interestRate)
                .emiAmount(emiAmount)
                .status(Loan.LoanStatus.PENDING)
                .build();

        Loan saved = loanRepository.save(loan);
        log.info("Loan applied id={} type={} amount={} user={}", saved.getId(), saved.getType(), saved.getAmount(), mobile);
        
        auditLogRepository.save(AuditLog.builder()
                .userId(user.getId())
                .action("LOAN_APPLY")
                .entity("LOAN")
                .description("Applied for " + request.getType() + " loan of ₹" + request.getAmount())
                .timestamp(LocalDateTime.now())
                .build());

        return mapToResponse(saved);
    }

    public List<LoanResponse> getMyLoans(String mobile) {
        User user = userRepository.findByMobile(mobile).orElseThrow();
        Customer customer = customerRepository.findByUserId(user.getId()).orElseThrow();
        return loanRepository.findByCustomerId(customer.getId())
                .stream().map(this::mapToResponse).toList();
    }

    public List<LoanEmiResponse> getMyEmiSchedule(String mobile, Long loanId) {
        User user = userRepository.findByMobile(mobile)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Customer customer = customerRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found"));
        if (!loan.getCustomerId().equals(customer.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Loan does not belong to you");
        }
        return loanEmiRepository.findByLoanIdOrderByEmiNoAsc(loanId).stream()
                .map(emi -> LoanEmiResponse.builder()
                        .id(emi.getId())
                        .emiNo(emi.getEmiNo())
                        .dueDate(emi.getDueDate())
                        .emiAmount(emi.getEmiAmount())
                        .status(emi.getStatus())
                        .build())
                .toList();
    }

    // ---------- MANAGER FUNCTIONS ----------

    public List<LoanResponse> getPendingLoans() {
        return loanRepository.findByStatusIn(List.of(Loan.LoanStatus.PENDING, Loan.LoanStatus.APPROVED))
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional
    public LoanResponse approveLoan(Long loanId, String managerMobile) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found"));
        if (loan.getStatus() != Loan.LoanStatus.PENDING) {
            throw new IllegalStateException("Only pending loans can be approved");
        }

        User manager = userRepository.findByMobile(managerMobile)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found"));
        loan.setStatus(Loan.LoanStatus.APPROVED);
        loan.setApprovedByManagerId(manager.getId());
        Loan saved = loanRepository.save(loan);
        auditLogRepository.save(AuditLog.builder()
                .userId(manager.getId())
                .action("LOAN_APPROVED")
                .entity("LOAN")
                .description("Approved loan ID " + loan.getId())
                .timestamp(LocalDateTime.now())
                .build());
        notifyCustomerLoanDecision(loan, "APPROVED", null);
        return mapToResponse(saved);
    }

    @Transactional
    public LoanResponse rejectLoan(Long loanId, String managerMobile, String remark) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found"));
        if (loan.getStatus() != Loan.LoanStatus.PENDING) {
            throw new IllegalStateException("Only pending loans can be rejected");
        }
        User manager = userRepository.findByMobile(managerMobile)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found"));
        loan.setStatus(Loan.LoanStatus.REJECTED);
        loan.setApprovedByManagerId(manager.getId());
        loan.setReviewRemark(remark);
        Loan saved = loanRepository.save(loan);
        auditLogRepository.save(AuditLog.builder()
                .userId(manager.getId())
                .action("LOAN_REJECTED")
                .entity("LOAN")
                .description("Rejected loan ID " + loan.getId() + ": " + remark)
                .timestamp(LocalDateTime.now())
                .build());
        notifyCustomerLoanDecision(loan, "REJECTED", remark);
        return mapToResponse(saved);
    }

    @Transactional
    public LoanResponse disburseApprovedLoan(Long loanId, String managerMobile) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found"));

        if (loan.getStatus() != Loan.LoanStatus.APPROVED) {
            throw new IllegalStateException("Loan must be approved before disbursement");
        }
        User manager = userRepository.findByMobile(managerMobile)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found"));

        Account account = accountRepository.findById(loan.getDestinationAccountId())
                .orElseThrow(() -> new ResourceNotFoundException("Destination account missing"));
        if (account.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new IllegalStateException("Cannot disburse funds into an inactive account");
        }

        loan.setStatus(Loan.LoanStatus.DISBURSED);
        loan.setDisbursedByManagerId(manager.getId());
        loan.setDisbursedAt(LocalDateTime.now());
        loanRepository.save(loan);
        log.info("Loan disbursed id={} amount={} managerId={}", loan.getId(), loan.getAmount(), manager.getId());

        // 2. Credit the customer's bank account
        account.setBalance(account.getBalance().add(loan.getAmount()));
        accountRepository.save(account);

        // 3. Create a transaction record
        String refNo = "LOAN" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Transaction txn = Transaction.builder()
                .accountId(account.getId())
                .refNo(refNo)
                .type(Transaction.TxnType.CREDIT)
                .mode(Transaction.TxnMode.LOAN_DISBURSEMENT)
                .amount(loan.getAmount())
                .balanceAfter(account.getBalance())
                .description(loan.getType() + " Loan Disbursement")
                .status(Transaction.TxnStatus.SUCCESS)
                .build();
        transactionRepository.save(txn);

        // 4. Generate EMI Schedule
        LocalDate nextDueDate = LocalDate.now().plusMonths(1);
        for (int i = 1; i <= loan.getTenureMonths(); i++) {
            LoanEmi emi = LoanEmi.builder()
                    .loanId(loan.getId())
                    .emiNo(i)
                    .dueDate(nextDueDate)
                    .emiAmount(loan.getEmiAmount())
                    .build();
            loanEmiRepository.save(emi);
            nextDueDate = nextDueDate.plusMonths(1);
        }

        // 5. Audit Log
        auditLogRepository.save(AuditLog.builder()
                .userId(manager.getId())
                .action("LOAN_DISBURSED")
                .entity("LOAN")
                .description("Disbursed ₹" + loan.getAmount() + " for Loan ID: " + loan.getId())
                .timestamp(LocalDateTime.now())
                .build());
        
        Customer loanCustomer = customerRepository.findById(loan.getCustomerId()).orElse(null);
        if (loanCustomer != null) {
            User loanUser = userRepository.findById(loanCustomer.getUserId()).orElse(null);
            if (loanUser != null && loanUser.getEmail() != null) {
                emailService.sendLoanDisbursementEmail(
                        loanUser.getEmail(),
                        loan.getType().name(),
                        loan.getAmount(),
                        loan.getEmiAmount(),
                        loan.getTenureMonths(),
                        loan.getInterestRate(),
                        account.getBalance()
                );
            }
        }
	        
        return mapToResponse(loan);
    }

    private void notifyCustomerLoanDecision(Loan loan, String status, String remark) {
        customerRepository.findById(loan.getCustomerId())
                .flatMap(customer -> userRepository.findById(customer.getUserId()))
                .ifPresent(user -> emailService.sendLoanDecisionEmail(
                        user.getEmail(), loan.getType().name(), loan.getAmount(), status, remark));
    }

    // ---------- HELPER FUNCTIONS ----------

    private BigDecimal calculateEmi(BigDecimal principal, BigDecimal annualRate, int months) {
        BigDecimal monthlyRate = annualRate.divide(BigDecimal.valueOf(1200), 10, RoundingMode.HALF_UP);
        double p = principal.doubleValue();
        double r = monthlyRate.doubleValue();
        double emi = (p * r * Math.pow(1 + r, months)) / (Math.pow(1 + r, months) - 1);
        return BigDecimal.valueOf(emi).setScale(2, RoundingMode.HALF_UP);
    }

    private LoanResponse mapToResponse(Loan loan) {
        String customerName = customerRepository.findById(loan.getCustomerId())
                .map(customer -> customer.getFirstName() + " " + customer.getLastName())
                .orElse("Customer");
        return LoanResponse.builder()
                .id(loan.getId())
                .customerId(loan.getCustomerId())
                .customerName(customerName)
                .destinationAccountId(loan.getDestinationAccountId())
                .type(loan.getType())
                .amount(loan.getAmount())
                .tenureMonths(loan.getTenureMonths())
                .interestRate(loan.getInterestRate())
                .emiAmount(loan.getEmiAmount())
                .status(loan.getStatus())
                .reviewRemark(loan.getReviewRemark())
                .approvedByManagerId(loan.getApprovedByManagerId())
                .disbursedByManagerId(loan.getDisbursedByManagerId())
                .createdAt(loan.getCreatedAt())
                .build();
    }
}
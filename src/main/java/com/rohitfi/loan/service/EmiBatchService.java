package com.rohitfi.loan.service;

import com.rohitfi.account.entity.Account;
import com.rohitfi.account.repository.AccountRepository;
import com.rohitfi.audit.document.AuditLog;
import com.rohitfi.audit.repository.AuditLogRepository;
import com.rohitfi.loan.entity.Loan;
import com.rohitfi.loan.entity.LoanEmi;
import com.rohitfi.loan.dto.EmiBatchResult;
import com.rohitfi.loan.repository.LoanEmiRepository;
import com.rohitfi.loan.repository.LoanRepository;
import com.rohitfi.transaction.entity.Transaction;
import com.rohitfi.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmiBatchService {

    private final LoanEmiRepository loanEmiRepository;
    private final LoanRepository loanRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final AuditLogRepository auditLogRepository;
    private final PlatformTransactionManager transactionManager;

    @Scheduled(cron = "0 0 1 * * *")
    public void processScheduledEmis() {
        processDueEmis(0L);
    }

    public EmiBatchResult processDueEmis(Long triggeredByUserId) {
        log.info("Starting Daily EMI Batch Processing...");

        LocalDate today = LocalDate.now();
        List<LoanEmi> dueEmis = loanEmiRepository.findByStatusInAndDueDateLessThanEqual(
                List.of(LoanEmi.EmiStatus.PENDING, LoanEmi.EmiStatus.LATE), today);

        if (dueEmis.isEmpty()) {
            log.info("No pending EMIs due for today.");
        }

        int successCount = 0;
        int failureCount = 0;
        int skippedCount = 0;
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);

        for (LoanEmi emi : dueEmis) {
            try {
                Boolean paid = transactionTemplate.execute(status -> processSingleEmi(emi.getId()));
                if (Boolean.TRUE.equals(paid)) {
                    successCount++;
                } else if (Boolean.FALSE.equals(paid)) {
                    failureCount++;
                } else {
                    skippedCount++;
                }
            } catch (Exception e) {
                log.error("Failed to process EMI ID {}", emi.getId(), e);
                failureCount++;
            }
        }

        log.info("Batch Processing Complete. Success: {}, Failed: {}", successCount, failureCount);
        EmiBatchResult result = EmiBatchResult.builder()
                .processingDate(today)
                .dueCount(dueEmis.size())
                .paidCount(successCount)
                .failedCount(failureCount)
                .skippedCount(skippedCount)
                .build();
        auditLogRepository.save(AuditLog.builder()
                .userId(triggeredByUserId == null ? 0L : triggeredByUserId)
                .action("BATCH_EMI_PROCESSING")
                .entity("SYSTEM")
                .description("Processed " + dueEmis.size() + " due EMIs. Paid: " + successCount
                        + ", failed: " + failureCount + ", skipped: " + skippedCount)
                .timestamp(LocalDateTime.now())
                .build());
        return result;
    }

    private Boolean processSingleEmi(Long emiId) {
        LoanEmi emi = loanEmiRepository.findByIdForUpdate(emiId)
                .orElseThrow(() -> new IllegalStateException("EMI no longer exists: " + emiId));
        if ((emi.getStatus() != LoanEmi.EmiStatus.PENDING && emi.getStatus() != LoanEmi.EmiStatus.LATE)
                || emi.getDueDate().isAfter(LocalDate.now())) {
            return null;
        }
        Loan loan = loanRepository.findById(emi.getLoanId())
                .orElseThrow(() -> new RuntimeException("Loan not found"));
        Account account = accountRepository.findById(loan.getDestinationAccountId())
                .orElseThrow(() -> new RuntimeException("Linked account not found"));

        if (account.getBalance().compareTo(emi.getEmiAmount()) >= 0) {
            // Success: Deduct balance
            account.setBalance(account.getBalance().subtract(emi.getEmiAmount()));
            accountRepository.save(account);

            // Update EMI Status
            emi.setStatus(LoanEmi.EmiStatus.PAID);
            loanEmiRepository.save(emi);

            // Record Transaction
            String refNo = "EMI" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            Transaction debitTxn = Transaction.builder()
                    .accountId(account.getId())
                    .refNo(refNo)
                    .type(Transaction.TxnType.DEBIT)
                    .mode(Transaction.TxnMode.EMI_REPAYMENT)
                    .amount(emi.getEmiAmount())
                    .balanceAfter(account.getBalance())
                    .description("Auto-deduction for Loan EMI #" + emi.getEmiNo())
                    .status(Transaction.TxnStatus.SUCCESS)
                    .build();
            transactionRepository.save(debitTxn);
            return true;
        } else {
            emi.setStatus(LoanEmi.EmiStatus.LATE);
            loanEmiRepository.save(emi);
            return false;
        }
    }
}
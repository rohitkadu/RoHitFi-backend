package com.rohitfi.loan.repository;

import com.rohitfi.loan.entity.LoanEmi;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface LoanEmiRepository extends JpaRepository<LoanEmi, Long> {
    
    List<LoanEmi> findByLoanIdOrderByEmiNoAsc(Long loanId);
    
    // Fetches all pending EMIs due on or before a specific date
    List<LoanEmi> findByStatusAndDueDateLessThanEqual(LoanEmi.EmiStatus status, LocalDate date);
    List<LoanEmi> findByStatusInAndDueDateLessThanEqual(List<LoanEmi.EmiStatus> statuses, LocalDate date);
    long countByStatus(LoanEmi.EmiStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from LoanEmi e where e.id = :id")
    java.util.Optional<LoanEmi> findByIdForUpdate(@Param("id") Long id);
}
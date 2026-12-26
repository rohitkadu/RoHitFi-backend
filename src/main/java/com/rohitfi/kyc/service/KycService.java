package com.rohitfi.kyc.service;

import com.rohitfi.auth.entity.User;
import com.rohitfi.auth.repository.UserRepository;
import com.rohitfi.audit.document.AuditLog;
import com.rohitfi.audit.repository.AuditLogRepository;
import com.rohitfi.common.exception.ResourceNotFoundException;
import com.rohitfi.customer.entity.Customer;
import com.rohitfi.customer.repository.CustomerRepository;
import com.rohitfi.kyc.document.KycDocument;
import com.rohitfi.kyc.dto.KycResponse;
import com.rohitfi.kyc.dto.KycSubmitRequest;
import com.rohitfi.kyc.repository.KycRepository;
import com.rohitfi.notification.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.Optional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class KycService {

    private final KycRepository kycRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final EmailService emailService;

    public KycResponse submitKyc(String mobile, KycSubmitRequest request) {
        User user = userRepository.findByMobile(mobile)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Customer customer = customerRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Complete profile before submitting KYC"));

        // Using placeholders to adhere to data security protocols regarding sensitive IDs
        String maskedNo = request.getDocumentType().equalsIgnoreCase("AADHAAR") 
                ? "XXXX-XXXX-" + customer.getAadhaarLast4() 
                : customer.getPan().substring(0, 2) + "*****" + customer.getPan().substring(7);

        Optional<KycDocument> existing = kycRepository.findByCustomerId(customer.getId());
        if (existing.isPresent() && existing.get().getStatus() != KycDocument.KycStatus.REJECTED) {
            throw new IllegalStateException("A KYC request already exists and is not rejected");
        }

        KycDocument kyc = existing.orElseGet(() -> KycDocument.builder()
                .customerId(customer.getId())
                .createdAt(LocalDateTime.now())
                .build());
        kyc.setDocumentType(request.getDocumentType());
        kyc.setMaskedDocumentNo(maskedNo);
        kyc.setDocumentUrl(request.getDocumentUrl());
        kyc.setStatus(KycDocument.KycStatus.PENDING);
        kyc.setManagerRemark(null);
        kyc.setVerifiedByManagerId(null);
        kyc.setUpdatedAt(LocalDateTime.now());

        KycDocument saved = kycRepository.save(kyc);
        log.info("KYC submitted id={} customerId={} user={}", saved.getId(), saved.getCustomerId(), mobile);
        return mapToResponse(saved);
    }

    public KycResponse getMyKycStatus(String mobile) {
        User user = userRepository.findByMobile(mobile)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Customer customer = customerRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        KycDocument kyc = kycRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("KYC not submitted yet"));

        return mapToResponse(kyc);
    }

    public List<KycResponse> getPendingKycRequests() {
        return kycRepository.findByStatus(KycDocument.KycStatus.PENDING)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public KycResponse verifyKyc(String kycId, boolean approved, String remark, Long managerId) {
        KycDocument kyc = kycRepository.findById(kycId)
                .orElseThrow(() -> new ResourceNotFoundException("KYC record not found"));
        if (kyc.getStatus() != KycDocument.KycStatus.PENDING) {
            throw new IllegalStateException("Only pending KYC submissions can be reviewed");
        }

        kyc.setStatus(approved ? KycDocument.KycStatus.VERIFIED : KycDocument.KycStatus.REJECTED);
        kyc.setManagerRemark(remark);
        kyc.setVerifiedByManagerId(managerId);
        kyc.setUpdatedAt(LocalDateTime.now());

        KycDocument saved = kycRepository.save(kyc);
        auditLogRepository.save(AuditLog.builder()
                .userId(managerId)
                .action(approved ? "KYC_APPROVED" : "KYC_REJECTED")
                .entity("KYC")
                .description((approved ? "Approved" : "Rejected") + " KYC submission " + saved.getId()
                        + (remark == null || remark.isBlank() ? "" : ": " + remark))
                .timestamp(LocalDateTime.now())
                .build());
        log.info("KYC updated id={} status={} managerId={}", saved.getId(), saved.getStatus(), managerId);
        customerRepository.findById(saved.getCustomerId())
                .flatMap(customer -> userRepository.findById(customer.getUserId()))
                .ifPresent(user -> emailService.sendKycDecisionEmail(
                        user.getEmail(), saved.getStatus().name(), saved.getManagerRemark()));
        return mapToResponse(saved);
    }

    private KycResponse mapToResponse(KycDocument doc) {
        String customerName = customerRepository.findById(doc.getCustomerId())
                .map(customer -> customer.getFirstName() + " " + customer.getLastName())
                .orElse("Customer");
        return KycResponse.builder()
                .id(doc.getId())
                .customerId(doc.getCustomerId())
                .customerName(customerName)
                .documentType(doc.getDocumentType())
                .maskedDocumentNo(doc.getMaskedDocumentNo())
                .documentUrl(doc.getDocumentUrl())
                .status(doc.getStatus())
                .managerRemark(doc.getManagerRemark())
                .createdAt(doc.getCreatedAt())
                .build();
    }
}
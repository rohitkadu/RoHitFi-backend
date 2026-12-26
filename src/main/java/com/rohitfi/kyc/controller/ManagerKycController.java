package com.rohitfi.kyc.controller;

import com.rohitfi.kyc.dto.KycResponse;
import com.rohitfi.kyc.service.KycService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/manager/kyc")
@RequiredArgsConstructor
public class ManagerKycController {

    private final KycService kycService;

    @GetMapping("/pending")
    public ResponseEntity<Map<String, Object>> getPendingKycRequests() {
        List<KycResponse> pending = kycService.getPendingKycRequests();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", pending.isEmpty()
                ? "No pending KYC requests."
                : "Pending KYC requests retrieved successfully.");
        response.put("data", pending);
        return ResponseEntity.ok(response);
    }
}

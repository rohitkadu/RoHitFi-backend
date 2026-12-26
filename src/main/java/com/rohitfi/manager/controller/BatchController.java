package com.rohitfi.manager.controller;

import com.rohitfi.loan.service.EmiBatchService;
import com.rohitfi.loan.dto.EmiBatchResult;
import com.rohitfi.auth.repository.UserRepository;
import com.rohitfi.common.exception.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.security.Principal;

@RestController
@RequestMapping("/api/manager/batch")
@RequiredArgsConstructor
@Tag(name = "Manager Batch Jobs", description = "Manually trigger background scheduled tasks")
@SecurityRequirement(name = "bearerAuth")
public class BatchController {

    private final EmiBatchService emiBatchService;
    private final UserRepository userRepository;

    @PostMapping("/run-emi-processing")
    @Operation(summary = "Manually trigger the overnight EMI deduction batch job")
    public ResponseEntity<EmiBatchResult> triggerEmiBatch(Principal principal) {
        Long managerId = userRepository.findByMobile(principal.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found"))
                .getId();
        return ResponseEntity.ok(emiBatchService.processDueEmis(managerId));
    }
}
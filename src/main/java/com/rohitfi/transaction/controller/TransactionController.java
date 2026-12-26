package com.rohitfi.transaction.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.Size;
import com.rohitfi.auth.entity.User;
import com.rohitfi.auth.repository.UserRepository;
import com.rohitfi.common.exception.ResourceNotFoundException;
import com.rohitfi.common.idempotency.IdempotencyKey;
import com.rohitfi.common.idempotency.IdempotencyService;
import com.rohitfi.transaction.dto.TransactionResponse;
import com.rohitfi.transaction.dto.TransferRequest;
import com.rohitfi.transaction.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
@Tag(name = "Transaction", description = "Money Transfers and Passbook Statements")
@SecurityRequirement(name = "bearerAuth")
public class TransactionController {

    private final TransactionService transactionService;
    private final IdempotencyService idempotencyService;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @PostMapping("/transfer")
    @Operation(summary = "Transfer money with Idempotency protection against double debiting")
    @Transactional
    public ResponseEntity<?> transferFunds(
            @Parameter(description = "Client-generated unique UUID to prevent duplicate charges", required = false)
            @RequestHeader(value = "Idempotency-Key", required = false) @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody TransferRequest request,
            Principal principal) {

        User user = userRepository.findByMobile(principal.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // A replay is valid only for the same owner and endpoint.
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<IdempotencyKey> existing = idempotencyService.getExistingKey(idempotencyKey);
            if (existing.isPresent()) {
                IdempotencyKey cached = existing.get();
                if (!cached.getUserId().equals(user.getId())
                        || !"/api/transactions/transfer".equals(cached.getRequestPath())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency key has already been used");
                }
                try {
                    TransactionResponse cachedResponse = objectMapper.readValue(
                            cached.getResponseBody(),
                            TransactionResponse.class
                    );
                    return ResponseEntity.status(cached.getResponseStatus()).body(cachedResponse);
                } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
                    throw new IllegalStateException("Stored idempotent transfer response is invalid", exception);
                }
            }
        }

        // 2. Execute transfer
        TransactionResponse response = transactionService.transferFunds(principal.getName(), request);

        // 3. Cache response against the Idempotency Key
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            idempotencyService.recordResponse(
                    idempotencyKey, 
                    user.getId(),
                    "/api/transactions/transfer", 
                    response, 
                    HttpStatus.OK.value()
            );
        }

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{accountNo}/statement")
    @Operation(summary = "Get transaction history for an account")
    public ResponseEntity<List<TransactionResponse>> getAccountStatement(
            @PathVariable String accountNo,
            Principal principal) {
        return ResponseEntity.ok(transactionService.getAccountStatement(principal.getName(), accountNo));
    }
}
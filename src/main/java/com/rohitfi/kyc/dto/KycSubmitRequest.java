package com.rohitfi.kyc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class KycSubmitRequest {
    
    @NotBlank(message = "Document type is required")
    @Pattern(regexp = "(?i)AADHAAR|PAN", message = "Document type must be Aadhaar or PAN")
    private String documentType; // e.g., "AADHAAR"

    @NotBlank(message = "Document URL is required")
    @Pattern(regexp = "^https://\\S+$", message = "Document URL must use HTTPS")
    @Size(max = 2048, message = "Document URL is too long")
    private String documentUrl; // In a real app, this would be an S3 link after file upload
}
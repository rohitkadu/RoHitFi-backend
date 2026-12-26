package com.rohitfi.notification.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class EmailService {

    private final RestClient restClient;

    @Value("${brevo.api-key:}")
    private String apiKey;

    @Value("${brevo.sender-email:rohitkadufreelance@gmail.com}")
    private String senderEmail;

    public EmailService() {
        this.restClient = RestClient.builder()
                .baseUrl("https://api.brevo.com/v3")
                .build();
    }

    /**
     * Centralized method to call Brevo SMTP API.
     * Includes explicit status checking and robust error extraction.
     */
    private void sendViaBrevoApi(String toEmail, String subject, String htmlContent) {
        if (toEmail == null || toEmail.isBlank()) {
            log.warn("Skipping email dispatch because recipient email is missing");
            return;
        }
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("brevo.api-key is not configured. Skipping email dispatch");
            return;
        }

        try {
            Map<String, Object> payload = Map.of(
                    "sender", Map.of("name", "RoHitFi Digital Banking & Finance", "email", senderEmail),
                    "to", List.of(Map.of("email", toEmail)),
                    "subject", subject,
                    "htmlContent", htmlContent
            );

            ResponseEntity<Void> response = restClient.post()
                    .uri("/smtp/email")
                    .header("api-key", apiKey)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("Email accepted by Brevo | Status: {}", response.getStatusCode());
            } else {
                log.warn("Brevo API returned unexpected email status {}", response.getStatusCode());
            }

        } catch (RestClientResponseException e) {
            log.error("Brevo rejected email request | HTTP status={} response={}",
                    e.getRawStatusCode(), e.getResponseBodyAsString());
        } catch (Exception e) {
            log.error("Failed to reach Brevo email API: {}", e.getMessage(), e);
        }
    }

    /* -------------------------
       Shared style helpers
       ------------------------- */

    private String wrapInBaseTemplate(String title, String preheader, String bodyHtml) {
        return "<!doctype html>"
                + "<html lang='en'>"
                + "<head>"
                + "<meta charset='utf-8'/>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1'/>"
                + "<title>" + escapeHtml(title) + "</title>"
                + "</head>"
                + "<body style='margin:0;padding:24px 12px;background:#f1f5f9;font-family:Arial,Helvetica,sans-serif;color:#0f172a;'>"
                + "<div style='display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;'>" + escapeHtml(preheader) + "</div>"
                + "<table role='presentation' cellpadding='0' cellspacing='0' width='100%' style='max-width:600px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:16px;overflow:hidden;'>"
                + "<tr><td style='padding:22px 26px;background:#0f172a;color:#ffffff;'>"
                + "<div style='font-size:20px;font-weight:700;letter-spacing:.2px;'>RoHitFi</div>"
                + "<div style='margin-top:5px;font-size:13px;color:#cbd5e1;'>" + escapeHtml(title) + "</div>"
                + "</td></tr>"
                + "<tr><td style='padding:26px;line-height:1.6;font-size:14px;color:#334155;'>" + bodyHtml + "</td></tr>"
                + "<tr><td style='padding:16px 26px;border-top:1px solid #e2e8f0;color:#64748b;font-size:12px;line-height:1.5;'>"
                + "This is an account notification from RoHitFi. If you did not expect it, contact customer support."
                + "<div style='margin-top:8px;color:#94a3b8;'>© " + LocalDateTime.now().getYear() + " RoHitFi</div>"
                + "</td></tr></table>"
                + "</body>"
                + "</html>";
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    /* -------------------------
       Email templates (modern / GenZ aesthetic)
       ------------------------- */

    @Async
    public void sendWelcomeEmail(String toEmail, String mobile) {
        String subject = "Welcome to RoHitFi";
        String preheader = "Your RoHitFi profile has been created.";
        String body = ""
                + "<h1 style='margin:0 0 12px;color:#0f172a;font-size:22px;'>Welcome to RoHitFi</h1>"
                + "<p style='margin:0 0 12px;'>Your profile linked to mobile number <strong>" + escapeHtml(mobile) + "</strong> has been created.</p>"
                + "<p style='margin:0;'>For your security, never share your password or one-time verification codes.</p>";

        sendViaBrevoApi(toEmail, subject, wrapInBaseTemplate(subject, preheader, body));
    }

    @Async
    public void sendKycDecisionEmail(String toEmail, String status, String remark) {
        boolean approved = "VERIFIED".equalsIgnoreCase(status);
        String subject = approved ? "Identity verification complete" : "Update on your identity verification";
        String body = "<h1 style='margin:0 0 12px;color:#0f172a;font-size:21px;'>"
                + (approved ? "Identity verified" : "Verification needs attention") + "</h1>"
                + "<p style='margin:0 0 12px;'>Your identity verification request was <strong>"
                + (approved ? "approved" : "not approved") + "</strong>.</p>"
                + (remark == null || remark.isBlank() ? "" : "<p style='margin:0;'>Review note: <strong>"
                + escapeHtml(remark) + "</strong></p>");
        sendViaBrevoApi(toEmail, subject, wrapInBaseTemplate(subject, "There is an update to your identity verification.", body));
    }

    @Async
    public void sendLoanDecisionEmail(String toEmail, String loanType, BigDecimal amount, String status, String remark) {
        boolean approved = "APPROVED".equalsIgnoreCase(status);
        String subject = approved ? "Loan application approved" : "Update on your loan application";
        String body = "<h1 style='margin:0 0 12px;color:#0f172a;font-size:21px;'>"
                + (approved ? "Loan approved" : "Loan application update") + "</h1>"
                + "<p style='margin:0 0 12px;'>Your <strong>" + escapeHtml(loanType)
                + "</strong> loan application for <strong>₹" + escapeHtml(String.valueOf(amount))
                + "</strong> was " + (approved ? "approved" : "declined") + ".</p>"
                + (remark == null || remark.isBlank() ? "" : "<p style='margin:0;'>Review note: <strong>"
                + escapeHtml(remark) + "</strong></p>")
                + (approved ? "<p style='margin:12px 0 0;'>The funds will be credited after disbursement.</p>" : "");
        sendViaBrevoApi(toEmail, subject, wrapInBaseTemplate(subject, "There is an update to your loan application.", body));
    }

    @Async
    public void sendTransactionReceipt(String toEmail, String refNo, BigDecimal amount, String type, BigDecimal balanceAfter) {
        String subject = "💳 Transaction Alert • " + refNo;
        String preheader = "A transaction just happened on your account.";
        String dateStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss"));
        String accent = type.equalsIgnoreCase("CREDIT") ? "#16a34a" : "#ef4444";

        String body = ""
                + "<div style='padding:18px; border-radius:12px; background:#ffffff;'>"
                + "  <h2 style='margin:0; font-size:18px; color:#0f172a;'>Transaction confirmed</h2>"
                + "  <p style='color:#374151; margin-top:10px;'>We processed a transaction on your account. Details below.</p>"

                + "  <div style='margin-top:12px; border-radius:10px; overflow:hidden; border:1px solid #eef2f7;'>"
                + "    <table style='width:100%; border-collapse:collapse; font-size:14px;'>"
                + row("Reference", refNo)
                + row("Date", dateStr)
                + rowWithColor("Type", type, accent)
                + row("Amount", "₹" + amount)
                + row("Available Balance", "₹" + balanceAfter)
                + "    </table>"
                + "  </div>"

                + "  <div style='margin-top:14px; padding:12px; border-radius:10px; background:#f8fafc; color:#374151; font-size:13px;'>"
                + "    If you did not authorize this, lock your account immediately from the dashboard or contact support."
                + "  </div>"
                + "</div>";

        sendViaBrevoApi(toEmail, subject, wrapInBaseTemplate(subject, preheader, body));
    }

    @Async
    public void sendLoanDisbursementEmail(String toEmail, String loanType, BigDecimal amount,
                                          BigDecimal emiAmount, Integer tenureMonths,
                                          BigDecimal interestRate, BigDecimal accountBalance) {
        String subject = "💰 Loan Disbursed • RoHitFi";
        String preheader = "Funds have been credited to your account.";
        String body = ""
                + "<div style='padding:18px; border-radius:12px; background:#ffffff;'>"
                + "  <h2 style='margin:0; font-size:18px; color:#0f172a;'>Loan Disbursed 🎉</h2>"
                + "  <p style='color:#374151; margin-top:10px;'>Your <strong>" + escapeHtml(loanType) + "</strong> loan has been approved and disbursed.</p>"

                + "  <div style='margin-top:12px; border-radius:10px; overflow:hidden; border:1px solid #eef2f7;'>"
                + "    <table style='width:100%; border-collapse:collapse; font-size:14px;'>"
                + row("Loan Type", loanType)
                + row("Disbursed Amount", "₹" + amount)
                + row("Interest Rate", interestRate + "% p.a.")
                + row("Tenure", tenureMonths + " months")
                + row("Monthly EMI", "₹" + emiAmount)
                + row("Updated Balance", "₹" + accountBalance)
                + "    </table>"
                + "  </div>"

                + "  <p style='margin-top:12px; color:#6b7280; font-size:13px;'>Your EMI schedule is active. View full details in your dashboard.</p>"
                + "</div>";

        sendViaBrevoApi(toEmail, subject, wrapInBaseTemplate(subject, preheader, body));
    }

    @Async
    public void sendInvestmentReceiptEmail(String toEmail, String assetName, int quantity, BigDecimal totalAmount, String orderType) {
        String subject = "📈 Trade Confirmed • " + assetName;
        String preheader = "Your investment order has been executed.";
        String color = orderType.equalsIgnoreCase("BUY") ? "#16a34a" : "#ef4444";
        String action = orderType.equalsIgnoreCase("BUY") ? "purchased" : "sold";

        String body = ""
                + "<div style='padding:18px; border-radius:12px; background:#ffffff;'>"
                + "  <h2 style='margin:0; font-size:18px; color:#0f172a;'>Trade Confirmation</h2>"
                + "  <p style='color:#374151; margin-top:10px;'>You have " + escapeHtml(action) + " <strong>" + quantity + "</strong> units of <strong>" + escapeHtml(assetName) + "</strong>.</p>"

                + "  <div style='margin-top:12px; border-radius:10px; overflow:hidden; border:1px solid #eef2f7;'>"
                + "    <table style='width:100%; border-collapse:collapse; font-size:14px;'>"
                + rowWithColor("Order Type", orderType, color)
                + row("Asset", assetName)
                + row("Quantity", quantity + " Units")
                + row("Total Value", "₹" + totalAmount)
                + "    </table>"
                + "  </div>"

                + "  <p style='margin-top:12px; color:#6b7280; font-size:13px;'>This is your official trade receipt. Check your portfolio for updated holdings.</p>"
                + "</div>";

        sendViaBrevoApi(toEmail, subject, wrapInBaseTemplate(subject, preheader, body));
    }

    /* -------------------------
       Small HTML helpers for table rows
       ------------------------- */

    private String row(String label, String value) {
        return "<tr style='border-top:1px solid #eef2f7;'><td style='padding:12px 10px; color:#6b7280; width:40%; vertical-align:top;'><strong>"
                + escapeHtml(label) + "</strong></td>"
                + "<td style='padding:12px 10px; color:#0f172a;'>" + escapeHtml(value) + "</td></tr>";
    }

    private String rowWithColor(String label, String value, String color) {
        return "<tr style='border-top:1px solid #eef2f7;'><td style='padding:12px 10px; color:#6b7280; width:40%; vertical-align:top;'><strong>"
                + escapeHtml(label) + "</strong></td>"
                + "<td style='padding:12px 10px; color:" + color + "; font-weight:700;'>" + escapeHtml(value) + "</td></tr>";
    }
}

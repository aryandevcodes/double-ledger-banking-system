package com.bank.ai.controller;

import com.bank.ai.service.AiAlertService;
import com.bank.ai.service.BankingAiCopilotService;
import com.bank.ledger.TreasuryAccountService;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated, read-only AI Copilot endpoints for Double Ledger.
 * Gracefully reports disabled status when {@code app.ai.enabled=false}.
 */
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class BankingAiController {

    private final ObjectProvider<BankingAiCopilotService> copilotServiceProvider;
    private final AiAlertService aiAlertService;
    private final TreasuryAccountService treasuryAccountService;

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        boolean enabled = copilotServiceProvider.getIfAvailable() != null;
        return ResponseEntity.ok(Map.of(
                "enabled", enabled,
                "readOnly", true,
                "engine", "Spring AI 2.0 (ToolCallingAdvisor)"
        ));
    }

    @PostMapping("/ask")
    public ResponseEntity<?> ask(@Valid @RequestBody AskRequest request) {
        BankingAiCopilotService copilotService = copilotServiceProvider.getIfAvailable();
        if (copilotService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "error", "AI Copilot is currently disabled. Set AI_ENABLED=true and configure OPENAI_API_KEY to enable it."
            ));
        }
        return ResponseEntity.ok(copilotService.ask(request.question().trim()));
    }

    @PostMapping("/parse-transaction-filter")
    public ResponseEntity<Map<String, Object>> parseTransactionFilter(@Valid @RequestBody AskRequest request) {
        BankingAiCopilotService copilotService = copilotServiceProvider.getIfAvailable();
        if (copilotService == null) {
            return ResponseEntity.ok(BankingAiCopilotService.parseFilterDeterministically(request.question().trim()));
        }
        return ResponseEntity.ok(copilotService.parseTransactionFilter(request.question().trim()));
    }

    @PostMapping("/alerts/scan")
    public ResponseEntity<Map<String, Object>> scanAlerts() {
        return ResponseEntity.ok(aiAlertService.scanAndNotify());
    }

    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @PostMapping("/ledger/reconcile-opening")
    public ResponseEntity<Map<String, Object>> reconcileOpeningVariance() {
        return ResponseEntity.ok(treasuryAccountService.reconcileHistoricalVariance());
    }

    public record AskRequest(
            @NotBlank(message = "Question cannot be empty")
            @Size(max = 500, message = "Question must be 500 characters or fewer")
            String question) {}
}

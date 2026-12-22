package com.bank.ai.service;

import com.bank.entity.Role;
import com.bank.entity.User;
import com.bank.service.access.OwnershipAuthorizationService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Spring AI 2.0 read-only Banking Copilot.
 *
 * <p>Executes deterministic, ownership-scoped, PII-masked {@link BankingAiTools} reads server-side
 * before invoking the model so that:
 * <ul>
 *   <li>Every number is strictly grounded in live double-entry ledger queries.</li>
 *   <li>RBAC isolation is enforced unconditionally in Java (never delegated to the LLM).</li>
 *   <li>Single-turn invocation avoids multi-turn {@code reasoning_content} incompatibilities with
 *       OpenAI-compatible providers like Groq.</li>
 * </ul>
 */
@Service
@ConditionalOnProperty(name = "app.ai.enabled", havingValue = "true")
public class BankingAiCopilotService {

    private static final String SYSTEM_PROMPT = """
            You are the Double Ledger Banking AI Copilot.
            Rules you must strictly follow:
            1. You are strictly READ-ONLY. Never claim to transfer money, reverse transactions, approve loans, or modify balances.
            2. Answer ONLY from the VERIFIED_LEDGER_CONTEXT provided below. Never invent or estimate numbers.
            3. Keep identifiers masked exactly as provided. Never ask for or repeat passwords, tokens, or full account numbers.
            4. If the caller asks for data not permitted by their role, state that it is restricted to authorized roles.
            5. If a user asks to perform a write action (e.g., send money, close account), politely direct them to the corresponding page in the Double Ledger UI.
            6. Present answers cleanly with short bullet points or compact Markdown tables when helpful. Always format amounts in Indian Rupees (₹) unless a different currency code is specified.
            """;

    private final ChatClient chatClient;
    private final BankingAiTools bankingAiTools;
    private final OwnershipAuthorizationService ownershipAuthorizationService;

    public BankingAiCopilotService(
            ChatClient.Builder chatClientBuilder,
            BankingAiTools bankingAiTools,
            OwnershipAuthorizationService ownershipAuthorizationService) {
        this.bankingAiTools = bankingAiTools;
        this.ownershipAuthorizationService = ownershipAuthorizationService;
        this.chatClient = chatClientBuilder
                .defaultSystem(SYSTEM_PROMPT)
                .build();
    }

    public CopilotResponse ask(String question) {
        User currentUser = ownershipAuthorizationService.requireCurrentUser();
        List<String> roles = currentUser.getRoles() == null
                ? List.of()
                : currentUser.getRoles().stream().map(r -> r.getName().name()).toList();

        boolean privileged = ownershipAuthorizationService.hasRole(currentUser, Role.RoleName.ROLE_ADMIN)
                || ownershipAuthorizationService.hasRole(currentUser, Role.RoleName.ROLE_AUDITOR)
                || ownershipAuthorizationService.hasRole(currentUser, Role.RoleName.ROLE_MANAGER);

        Map<String, Object> verifiedContext = new LinkedHashMap<>();
        verifiedContext.put("callerRoles", roles);
        verifiedContext.put("accountOverview", bankingAiTools.getMyAccountOverview());
        verifiedContext.put("ledgerSummary", bankingAiTools.getMyLedgerSummary());
        verifiedContext.put("recentTransactions", bankingAiTools.getMyRecentTransactions(10));
        if (privileged) {
            verifiedContext.put("globalLedgerIntegrity", bankingAiTools.checkGlobalLedgerIntegrity());
        }

        String groundedPrompt = "VERIFIED_LEDGER_CONTEXT:\n" + verifiedContext
                + "\n\nUSER_QUESTION:\n" + question;

        String answer = chatClient.prompt()
                .user(groundedPrompt)
                .call()
                .content();

        return new CopilotResponse(
                answer != null && !answer.isBlank()
                        ? answer
                        : "I couldn't generate an answer right now. Please try rephrasing your question.",
                roles,
                true
        );
    }

    /**
     * Parses a natural-language transaction search prompt into safe, structured filter parameters.
     * Falls back cleanly to {@link #parseFilterDeterministically(String)} if LLM parsing fails.
     */
    public Map<String, Object> parseTransactionFilter(String query) {
        Map<String, Object> fallback = parseFilterDeterministically(query);
        try {
            String raw = chatClient.prompt()
                    .system("""
                            Extract transaction filter criteria from the user query.
                            Reply with ONLY compact key=value pairs separated by newlines (no markdown, no prose):
                            minAmount=<number or empty>
                            maxAmount=<number or empty>
                            status=<SUCCESS|COMPLETED|PENDING|FAILED|REVERSED or empty>
                            keyword=<single counterparty/name/bank word or empty>
                            """)
                    .user(query)
                    .call()
                    .content();

            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            Map<String, Object> parsed = new LinkedHashMap<>(fallback);
            for (String line : raw.split("\n")) {
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String key = line.substring(0, eq).trim();
                String val = line.substring(eq + 1).trim();
                if (val.isEmpty() || "null".equalsIgnoreCase(val) || "none".equalsIgnoreCase(val)) continue;
                switch (key) {
                    case "minAmount" -> {
                        try { parsed.put("minAmount", Double.parseDouble(val.replaceAll("[^0-9.]", ""))); } catch (NumberFormatException ignored) {}
                    }
                    case "maxAmount" -> {
                        try { parsed.put("maxAmount", Double.parseDouble(val.replaceAll("[^0-9.]", ""))); } catch (NumberFormatException ignored) {}
                    }
                    case "status" -> {
                        String upper = val.toUpperCase();
                        if (List.of("SUCCESS", "COMPLETED", "PENDING", "FAILED", "REVERSED").contains(upper)) {
                            parsed.put("status", upper);
                        }
                    }
                    case "keyword" -> parsed.put("keyword", val);
                    default -> {}
                }
            }
            parsed.put("source", "ai");
            return parsed;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    public static Map<String, Object> parseFilterDeterministically(String query) {
        Map<String, Object> result = new LinkedHashMap<>();
        String lower = query.toLowerCase();

        java.util.regex.Matcher aboveMatcher = java.util.regex.Pattern
                .compile("(?:above|over|greater than|more than|min(?:imum)?|>)\\s*₹?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)")
                .matcher(lower);
        if (aboveMatcher.find()) {
            try {
                result.put("minAmount", Double.parseDouble(aboveMatcher.group(1).replace(",", "")));
            } catch (NumberFormatException ignored) {}
        }

        java.util.regex.Matcher belowMatcher = java.util.regex.Pattern
                .compile("(?:below|under|less than|max(?:imum)?|<)\\s*₹?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)")
                .matcher(lower);
        if (belowMatcher.find()) {
            try {
                result.put("maxAmount", Double.parseDouble(belowMatcher.group(1).replace(",", "")));
            } catch (NumberFormatException ignored) {}
        }

        if (lower.contains("pending")) result.put("status", "PENDING");
        else if (lower.contains("failed")) result.put("status", "FAILED");
        else if (lower.contains("reversed")) result.put("status", "REVERSED");
        else if (lower.contains("success") || lower.contains("completed")) result.put("status", "SUCCESS");

        for (String name : List.of("aarav", "priya", "rohan", "kavya", "neha", "hdfc", "sbi", "icici", "treasury")) {
            if (lower.contains(name)) {
                result.put("keyword", name);
                break;
            }
        }
        result.put("source", "deterministic");
        return result;
    }

    public record CopilotResponse(String answer, List<String> roleScope, boolean readOnly) {}
}

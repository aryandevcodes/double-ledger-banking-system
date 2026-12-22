package com.bank.ai.service;

import com.bank.dto.account.AccountResponseDTO;
import com.bank.dto.composite.AccountOverviewDTO;
import com.bank.dto.transaction.TransactionResponseDTO;
import com.bank.entity.Account;
import com.bank.entity.Role;
import com.bank.entity.User;
import com.bank.repository.AccountRepository;
import com.bank.repository.LedgerRepository;
import com.bank.service.access.OwnershipAuthorizationService;
import com.bank.service.composite.CompositeBankingService;
import com.bank.service.transaction.TransactionService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only, ownership-scoped Spring AI 2.0 tools for the Double Ledger Banking Copilot.
 *
 * <p>Every tool resolves the caller strictly from {@link OwnershipAuthorizationService#requireCurrentUser()}
 * so prompt-injection cannot access another user's data. All sensitive identifiers are masked before
 * returning to the model.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BankingAiTools {

    private final OwnershipAuthorizationService ownershipAuthorizationService;
    private final CompositeBankingService compositeBankingService;
    private final TransactionService transactionService;
    private final AccountRepository accountRepository;
    private final LedgerRepository ledgerRepository;

    @Tool(description = "Get the authenticated user's accounts, live double-entry ledger total balance, and active UPI profile count. Identifiers are masked for privacy.")
    public Map<String, Object> getMyAccountOverview() {
        User user = ownershipAuthorizationService.requireCurrentUser();
        AccountOverviewDTO overview = compositeBankingService.getMyOverview(user.getId());

        List<Map<String, Object>> maskedAccounts = overview.getAccounts().stream()
                .map(this::toMaskedAccount)
                .toList();

        return Map.of(
                "totalAccounts", overview.getTotalAccounts(),
                "totalDerivedLedgerBalance", overview.getTotalBalance() != null ? overview.getTotalBalance() : BigDecimal.ZERO,
                "activeUpiProfiles", overview.getActiveUpiProfiles(),
                "totalTransactions", overview.getTotalTransactions(),
                "accounts", maskedAccounts
        );
    }

    @Tool(description = "Get the authenticated user's recent transactions with masked account numbers, amount, status, and timestamp. Limit is capped between 1 and 20.")
    public Map<String, Object> getMyRecentTransactions(
            @ToolParam(description = "Number of recent transactions to return (1 to 20)") int limit) {
        User user = ownershipAuthorizationService.requireCurrentUser();
        int safeLimit = Math.max(1, Math.min(limit, 20));

        List<Map<String, Object>> recent = transactionService.getTransactionsForUser(user.getId()).stream()
                .limit(safeLimit)
                .map(this::toMaskedTransaction)
                .toList();

        return Map.of(
                "returnedCount", recent.size(),
                "transactions", recent
        );
    }

    @Tool(description = "Calculate the authenticated user's deterministic ledger summary: total credited (received), total debited (sent), and net derived balance across all owned accounts.")
    public Map<String, Object> getMyLedgerSummary() {
        User user = ownershipAuthorizationService.requireCurrentUser();
        List<Account> accounts = accountRepository.findByCustomerUserId(user.getId());

        BigDecimal totalCredited = BigDecimal.ZERO;
        BigDecimal totalDebited = BigDecimal.ZERO;
        BigDecimal netBalance = BigDecimal.ZERO;

        for (Account account : accounts) {
            BigDecimal credit = ledgerRepository.calculateReceivedBalance(account.getId());
            BigDecimal debit = ledgerRepository.calculateSentBalance(account.getId());
            BigDecimal balance = ledgerRepository.calculateBalance(account.getId());
            totalCredited = totalCredited.add(credit != null ? credit : BigDecimal.ZERO);
            totalDebited = totalDebited.add(debit != null ? debit : BigDecimal.ZERO);
            netBalance = netBalance.add(balance != null ? balance : BigDecimal.ZERO);
        }

        return Map.of(
                "accountCount", accounts.size(),
                "totalCredited", totalCredited,
                "totalDebited", totalDebited,
                "derivedNetBalance", netBalance
        );
    }

    @Tool(description = "Verify global double-entry ledger integrity (total credits minus total debits across all accounts). Restricted strictly to ROLE_ADMIN, ROLE_AUDITOR, and ROLE_MANAGER.")
    public Map<String, Object> checkGlobalLedgerIntegrity() {
        User user = ownershipAuthorizationService.requireCurrentUser();
        boolean privileged = ownershipAuthorizationService.hasRole(user, Role.RoleName.ROLE_ADMIN)
                || ownershipAuthorizationService.hasRole(user, Role.RoleName.ROLE_AUDITOR)
                || ownershipAuthorizationService.hasRole(user, Role.RoleName.ROLE_MANAGER);

        if (!privileged) {
            return Map.of(
                    "authorized", false,
                    "message", "Global ledger integrity checks are restricted to ADMIN, AUDITOR, and MANAGER roles."
            );
        }

        List<Account> allAccounts = accountRepository.findAll();
        BigDecimal totalCredits = BigDecimal.ZERO;
        BigDecimal totalDebits = BigDecimal.ZERO;

        for (Account account : allAccounts) {
            BigDecimal c = ledgerRepository.calculateReceivedBalance(account.getId());
            BigDecimal d = ledgerRepository.calculateSentBalance(account.getId());
            totalCredits = totalCredits.add(c != null ? c : BigDecimal.ZERO);
            totalDebits = totalDebits.add(d != null ? d : BigDecimal.ZERO);
        }

        BigDecimal variance = totalCredits.subtract(totalDebits);
        return Map.of(
                "authorized", true,
                "accountsChecked", allAccounts.size(),
                "totalCredits", totalCredits,
                "totalDebits", totalDebits,
                "variance", variance,
                "balanced", variance.compareTo(BigDecimal.ZERO) == 0
        );
    }

    private Map<String, Object> toMaskedAccount(AccountResponseDTO dto) {
        return Map.of(
                "accountNumber", BankingMaskingUtil.maskAccountNumber(dto.getAccountNumber()),
                "currency", dto.getCurrencyCode() != null ? dto.getCurrencyCode() : "INR",
                "balance", dto.getBalance() != null ? dto.getBalance() : BigDecimal.ZERO,
                "status", dto.getStatus() != null ? dto.getStatus().name() : "UNKNOWN",
                "kycStatus", dto.getKycStatus() != null ? dto.getKycStatus().name() : "UNKNOWN"
        );
    }

    private Map<String, Object> toMaskedTransaction(TransactionResponseDTO dto) {
        return Map.of(
                "transactionId", dto.getTransactionId() != null ? dto.getTransactionId() : 0L,
                "from", BankingMaskingUtil.maskAccountNumber(dto.getSenderAccountNumber()),
                "to", BankingMaskingUtil.maskAccountNumber(dto.getReceiverAccountNumber()),
                "amount", dto.getAmount() != null ? dto.getAmount() : BigDecimal.ZERO,
                "status", dto.getStatus() != null ? dto.getStatus().name() : "UNKNOWN",
                "date", dto.getTransactionDate() != null ? dto.getTransactionDate().toString() : "N/A"
        );
    }
}

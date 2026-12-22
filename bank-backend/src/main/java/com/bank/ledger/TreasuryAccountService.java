package com.bank.ledger;

import com.bank.entity.Account;
import com.bank.entity.Bank;
import com.bank.entity.Customer;
import com.bank.entity.Status;
import com.bank.repository.AccountRepository;
import com.bank.repository.BankRepository;
import com.bank.repository.CustomerRepository;
import com.bank.repository.LedgerRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides the system Opening Equity / Reserve Treasury account so that opening deposits and
 * admin adjustments always post balanced double-entry DEBIT + CREDIT pairs.
 */
@Service
@RequiredArgsConstructor
public class TreasuryAccountService {

    public static final String TREASURY_ACCOUNT_NUMBER = "SYSTEM_RESERVE_TREASURY";
    public static final String TREASURY_CUSTOMER_ID = "SYSTEM_TREASURY";

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final BankRepository bankRepository;
    private final LedgerRepository ledgerRepository;
    private final LedgerWriter ledgerWriter;

    @Transactional
    public Account getOrCreateTreasuryAccount(Bank preferredBank) {
        Account existing = accountRepository.findByAccountNumber(TREASURY_ACCOUNT_NUMBER);
        if (existing != null) {
            return existing;
        }

        Bank bank = preferredBank;
        if (bank == null) {
            bank = bankRepository.findAll().stream()
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("At least one bank is required to initialize the Treasury account."));
        }

        Customer treasuryCustomer = customerRepository.findById(TREASURY_CUSTOMER_ID)
                .orElseGet(() -> customerRepository.save(Customer.builder()
                        .id(TREASURY_CUSTOMER_ID)
                        .fullName("System Reserve Treasury")
                        .email("treasury@system.internal")
                        .phoneNumber("+910000000000")
                        .age(0)
                        .address("System Opening Equity Counterparty")
                        .kycStatus(Status.COMPLETED)
                        .customerStatus(Status.ACTIVE)
                        .build()));

        return accountRepository.save(Account.builder()
                .accountNumber(TREASURY_ACCOUNT_NUMBER)
                .currencyCode("INR")
                .balance(BigDecimal.ZERO)
                .status(Status.ACTIVE)
                .bank(bank)
                .customer(treasuryCustomer)
                .build());
    }

    /**
     * One-time, idempotent reconciliation for historical single-sided opening credits.
     * Posts the single missing counter-entry to {@link #TREASURY_ACCOUNT_NUMBER} so global
     * {@code SUM(CREDIT) == SUM(DEBIT)} with zero variance.
     */
    @Transactional
    public Map<String, Object> reconcileHistoricalVariance() {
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
        if (variance.compareTo(BigDecimal.ZERO) == 0) {
            return Map.of(
                    "reconciled", false,
                    "message", "Ledger is already perfectly balanced (variance = 0.00).",
                    "variance", BigDecimal.ZERO,
                    "balanced", true
            );
        }

        Account treasury = getOrCreateTreasuryAccount(null);
        String refId = "OPENING_EQUITY_RECONCILIATION_" + System.currentTimeMillis();
        if (variance.compareTo(BigDecimal.ZERO) > 0) {
            ledgerWriter.postDebit(treasury.getId(), variance, refId);
        } else {
            ledgerWriter.postCredit(treasury.getId(), variance.abs(), refId);
        }

        return Map.of(
                "reconciled", true,
                "referenceId", refId,
                "adjustmentAmount", variance,
                "treasuryAccount", TREASURY_ACCOUNT_NUMBER,
                "balanced", true
        );
    }
}

package com.bank.ai.service;

import com.bank.dto.transaction.TransactionResponseDTO;
import com.bank.entity.Notification;
import com.bank.entity.Role;
import com.bank.entity.Status;
import com.bank.entity.User;
import com.bank.repository.CustomerRepository;
import com.bank.repository.NotificationRepository;
import com.bank.service.access.OwnershipAuthorizationService;
import com.bank.service.notification.NotificationService;
import com.bank.service.transaction.TransactionService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates instant, RBAC-scoped banking alerts and persists them into the existing
 * {@link NotificationService} Notification Center (zero database schema changes).
 */
@Service
@RequiredArgsConstructor
public class AiAlertService {

    private static final BigDecimal HIGH_VALUE_THRESHOLD = new BigDecimal("100000.00");

    private final OwnershipAuthorizationService ownershipAuthorizationService;
    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final BankingAiTools bankingAiTools;
    private final TransactionService transactionService;
    private final CustomerRepository customerRepository;

    @Transactional
    public Map<String, Object> scanAndNotify() {
        User currentUser = ownershipAuthorizationService.requireCurrentUser();
        Long userId = currentUser.getId();
        String today = LocalDate.now().toString();

        boolean isAdminOrAuditorOrManager =
                ownershipAuthorizationService.hasRole(currentUser, Role.RoleName.ROLE_ADMIN)
                        || ownershipAuthorizationService.hasRole(currentUser, Role.RoleName.ROLE_AUDITOR)
                        || ownershipAuthorizationService.hasRole(currentUser, Role.RoleName.ROLE_MANAGER);
        boolean isKycReviewer =
                ownershipAuthorizationService.hasRole(currentUser, Role.RoleName.ROLE_ADMIN)
                        || ownershipAuthorizationService.hasRole(currentUser, Role.RoleName.ROLE_MANAGER)
                        || ownershipAuthorizationService.hasRole(currentUser, Role.RoleName.ROLE_CUSTOMER_MANAGER);

        List<String> createdTitles = new ArrayList<>();
        List<String> existingRefs = notificationRepository
                .findByUserIdAndIsReadFalseOrderByCreatedAtDesc(userId)
                .stream()
                .map(Notification::getReferenceId)
                .filter(ref -> ref != null)
                .toList();

        // 1. Ledger Balance Variance Check (privileged roles only)
        if (isAdminOrAuditorOrManager) {
            Map<String, Object> integrity = bankingAiTools.checkGlobalLedgerIntegrity();
            boolean balanced = Boolean.TRUE.equals(integrity.get("balanced"));
            String refId = "AI-LEDGER-" + (balanced ? "BALANCED-" : "VARIANCE-") + today;
            if (!existingRefs.contains(refId)) {
                String title = balanced
                        ? "Ledger Integrity Verified"
                        : "Ledger Variance Detected";
                String message = balanced
                        ? "All " + integrity.get("accountsChecked")
                                + " accounts balanced: credits ₹" + format(integrity.get("totalCredits"))
                                + " match debits ₹" + format(integrity.get("totalDebits"))
                                + " (variance ₹0.00)."
                        : "Variance of ₹" + format(integrity.get("variance"))
                                + " detected across " + integrity.get("accountsChecked")
                                + " accounts. Immediate audit recommended.";
                notificationService.createNotification(
                        userId, title, message, Notification.NotificationType.SYSTEM_ALERT, refId, "AI_ALERT");
                createdTitles.add(title);
            }
        }

        // 2. Large Transfer & Exception Scan (strictly scoped by role)
        List<TransactionResponseDTO> scopedTxns = isAdminOrAuditorOrManager
                ? transactionService.getAllTransactionsWithoutFilter()
                : transactionService.getTransactionsForUser(userId);

        long highValueCount = scopedTxns.stream()
                .filter(t -> t.getAmount() != null && t.getAmount().compareTo(HIGH_VALUE_THRESHOLD) >= 0)
                .count();
        if (highValueCount > 0) {
            String refId = "AI-HIGHVAL-" + today;
            if (!existingRefs.contains(refId)) {
                String title = highValueCount + " High-Value Transfer Alert(s)";
                String message = "Detected " + highValueCount + " transfer(s) at or above ₹1,00,000.00 within your authorized scope.";
                notificationService.createNotification(
                        userId, title, message, Notification.NotificationType.SYSTEM_ALERT, refId, "AI_ALERT");
                createdTitles.add(title);
            }
        }

        long exceptionCount = scopedTxns.stream()
                .filter(t -> t.getStatus() == Status.FAILED || t.getStatus() == Status.REVERSED)
                .count();
        if (exceptionCount > 0) {
            String refId = "AI-EXCEPT-" + today;
            if (!existingRefs.contains(refId)) {
                String title = exceptionCount + " Transfer Exception(s)";
                String message = "Found " + exceptionCount + " failed or reversed transfer(s) requiring review.";
                notificationService.createNotification(
                        userId, title, message, Notification.NotificationType.SYSTEM_ALERT, refId, "AI_ALERT");
                createdTitles.add(title);
            }
        }

        // 3. KYC Queue Milestone Alert (staff KYC reviewers only)
        if (isKycReviewer) {
            long pendingKyc = customerRepository.findAll().stream()
                    .filter(c -> c.getKycStatus() == Status.PENDING)
                    .count();
            if (pendingKyc > 0) {
                String refId = "AI-KYC-" + today;
                if (!existingRefs.contains(refId)) {
                    String title = pendingKyc + " KYC Review(s) Pending";
                    String message = pendingKyc + " customer record(s) are currently awaiting KYC verification.";
                    notificationService.createNotification(
                            userId, title, message, Notification.NotificationType.SYSTEM_ALERT, refId, "AI_ALERT");
                    createdTitles.add(title);
                }
            }
        }

        return Map.of(
                "alertsCreated", createdTitles.size(),
                "alerts", createdTitles,
                "unreadCount", notificationService.getUnreadCount(userId)
        );
    }

    private String format(Object val) {
        if (val instanceof BigDecimal bd) {
            return bd.setScale(2, RoundingMode.HALF_UP).toPlainString();
        }
        return String.valueOf(val);
    }
}

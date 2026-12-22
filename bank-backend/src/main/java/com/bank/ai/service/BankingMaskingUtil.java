package com.bank.ai.service;

/**
 * Masks sensitive banking identifiers before any data is exposed to an external LLM.
 */
public final class BankingMaskingUtil {

    private BankingMaskingUtil() {}

    public static String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.isBlank()) {
            return "XXXX";
        }
        String trimmed = accountNumber.trim();
        if (trimmed.length() <= 4) {
            return "XXXX";
        }
        return "XXXX-XXXX-" + trimmed.substring(trimmed.length() - 4);
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@", 2);
        String local = parts[0];
        String visible = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
        return visible + "***@" + parts[1];
    }

    public static String maskUpiId(String upiId) {
        if (upiId == null || !upiId.contains("@")) {
            return "***";
        }
        String[] parts = upiId.split("@", 2);
        String handle = parts[0];
        String visible = handle.length() <= 2 ? handle.substring(0, 1) : handle.substring(0, 2);
        return visible + "***@" + parts[1];
    }
}

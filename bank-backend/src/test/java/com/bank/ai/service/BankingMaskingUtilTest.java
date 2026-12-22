package com.bank.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BankingMaskingUtilTest {

    @Test
    void masksAccountNumberKeepingLastFour() {
        assertEquals("XXXX-XXXX-7890", BankingMaskingUtil.maskAccountNumber("1234567890"));
        assertEquals("XXXX", BankingMaskingUtil.maskAccountNumber("1234"));
        assertEquals("XXXX", BankingMaskingUtil.maskAccountNumber(null));
    }

    @Test
    void masksEmailAndUpiSafely() {
        assertEquals("ar***@workzen.com", BankingMaskingUtil.maskEmail("aryan@workzen.com"));
        assertEquals("ar***@okaxis", BankingMaskingUtil.maskUpiId("aryan@okaxis"));
        assertEquals("***", BankingMaskingUtil.maskEmail("invalid"));
    }
}

package com.banking.utility;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class AccountNumberGenerator {
    private static final long MIN = 1_000_000_000L;        // 10 digits
    private static final long MAX_EXCLUSIVE = 10_000_000_000L;

    private AccountNumberGenerator() { }

    /** Random 10-digit number. Uniqueness is enforced by the PRIMARY KEY; callers retry on collision. */
    public static long generateAccountNumber() {
        return ThreadLocalRandom.current().nextLong(MIN, MAX_EXCLUSIVE);
    }

    /** e.g. TXN3F9A1C77B2D0 (15 chars, fits VARCHAR(50)). */
    public static String generateTransactionReference() {
        return "TXN" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}
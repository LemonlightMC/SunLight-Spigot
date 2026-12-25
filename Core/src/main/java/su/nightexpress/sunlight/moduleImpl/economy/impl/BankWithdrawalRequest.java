package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.math.BigDecimal;
import java.util.UUID;

public record BankWithdrawalRequest(
        String id,
        BankAccount bank,
        PlayerAccount account,
        Currency currency,
        BigDecimal gross,
        BigDecimal fee,
        BigDecimal tax,
        BigDecimal net,
        long createdAt,
        long expiresAt,
        BankWithdrawalStatus status, // PENDING, APPROVED, DENIED, EXPIRED, EXECUTED, FAILED
        UUID resolverId,
        String note) {

    public BankWithdrawalRequest(
            String id,
            BankAccount bank,
            PlayerAccount account,
            Currency currency,
            BigDecimal gross,
            BigDecimal fee,
            BigDecimal tax,
            BigDecimal net,
            long createdAt,
            long expiresAt) {
        this(id, bank,
                account, currency, gross, fee, tax, net, createdAt, expiresAt, BankWithdrawalStatus.PENDING,
                null, null);
    }

    public boolean isPending() {
        return BankWithdrawalStatus.PENDING.equals(status)
                && (expiresAt <= 0L || System.currentTimeMillis() <= expiresAt);
    }

    public boolean isExpired() {
        return BankWithdrawalStatus.PENDING.equals(status) && expiresAt > 0L && System.currentTimeMillis() > expiresAt;
    }

    public BankWithdrawalRequest withStatus(final BankWithdrawalStatus status, final UUID resolverId,
            final String note) {
        return new BankWithdrawalRequest(id,
                bank,
                account, currency, gross, fee, tax, net, createdAt, expiresAt,
                status, resolverId, note);
    }

    public static enum BankWithdrawalStatus {
        PENDING,
        APPROVED,
        DENIED,
        EXPIRED,
        EXECUTED,
        FAILED;

        public static BankWithdrawalStatus fromInput(final String input) {
            if (input == null) {
                return null;
            }
            try {
                return BankWithdrawalStatus.valueOf(input.trim().toUpperCase());
            } catch (final IllegalArgumentException ex) {
                return null;
            }
        }
    }
}

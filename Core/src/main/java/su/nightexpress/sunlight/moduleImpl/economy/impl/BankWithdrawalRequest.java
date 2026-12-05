package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.UUID;

public record BankWithdrawalRequest(
        String id,
        String bankId,
        UUID actorId,
        String currencyId,
        double gross,
        double fee,
        double tax,
        double net,
        long createdAt,
        long expiresAt,
        String status, // PENDING, APPROVED, DENIED, EXPIRED, EXECUTED, FAILED
        UUID resolverId,
        String note
) {
    public boolean isPending() {
        return "PENDING".equalsIgnoreCase(status) && (expiresAt <= 0L || System.currentTimeMillis() <= expiresAt);
    }

    public BankWithdrawalRequest withStatus(String status, UUID resolverId, String note) {
        return new BankWithdrawalRequest(id, bankId, actorId, currencyId, gross, fee, tax, net, createdAt, expiresAt, status, resolverId, note);
    }
}

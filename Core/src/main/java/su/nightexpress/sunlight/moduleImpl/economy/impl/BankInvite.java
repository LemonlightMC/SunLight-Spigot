package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.UUID;

public record BankInvite(
        BankAccount bank,
        UUID inviterId,
        UUID targetId,
        long createdAt,
        long expiresAt) {

    public BankInvite(
            BankAccount bank,
            UUID inviterId,
            UUID targetId,
            long expiresAtOffset) {
        final long now = System.currentTimeMillis();
        this(bank, inviterId, targetId, now, now + expiresAtOffset);
    }

    public boolean isExpired() {
        return expiresAt > 0L && System.currentTimeMillis() > expiresAt;
    }
}

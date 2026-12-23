package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.UUID;

public record BankInvite(
        BankAccount bank,
        UUID inviterId,
        String inviterName,
        UUID targetId,
        String targetName,
        long createdAt,
        long expiresAt) {

    public BankInvite(
            BankAccount bank,
            UUID inviterId,
            String inviterName,
            UUID targetId,
            String targetName,
            long expiresAtOffset) {
        final long now = System.currentTimeMillis();
        this(bank, inviterId, inviterName, targetId, targetName, now, now + expiresAtOffset);
    }

    public boolean isExpired() {
        return expiresAt > 0L && System.currentTimeMillis() > expiresAt;
    }
}

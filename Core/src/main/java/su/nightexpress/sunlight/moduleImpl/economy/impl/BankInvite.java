package su.nightexpress.sunlight.moduleImpl.economy.impl;

import java.util.UUID;

public record BankInvite(
        String bankId,
        UUID inviterId,
        UUID targetId,
        long createdAt,
        long expiresAt
) {
    public boolean isExpired() {
        return expiresAt > 0L && System.currentTimeMillis() > expiresAt;
    }
}

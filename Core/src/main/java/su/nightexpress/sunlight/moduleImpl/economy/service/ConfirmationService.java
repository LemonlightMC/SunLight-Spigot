package su.nightexpress.sunlight.moduleImpl.economy.service;

import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ConfirmationService {

    public static class ConfirmationPending {
        public final String token;
        public final UUID actorId;
        public final String operation;
        public final String targetId;
        public final String currencyId;
        public final double gross;
        public final double fee;
        public final double tax;
        public final double net;
        public final Runnable action;
        public final long expiresAt;

        public ConfirmationPending(String token, UUID actorId, String operation, String targetId, String currencyId,
                double gross, double fee, double tax, double net, Runnable action, long expiresAt) {
            this.token = token;
            this.actorId = actorId;
            this.operation = operation;
            this.targetId = targetId;
            this.currencyId = currencyId;
            this.gross = gross;
            this.fee = fee;
            this.tax = tax;
            this.net = net;
            this.action = action;
            this.expiresAt = expiresAt;
        }
    }

    private final Map<UUID, ConfirmationPending> pendingByActor = new ConcurrentHashMap<>();

    public ConfirmationPending create(UUID actorId, String operation, String targetId, Currency currency, double gross,
            double fee,
            double tax, double net, Runnable action, int timeoutSeconds) {
        String token = UUID.randomUUID().toString().substring(0, 8);
        ConfirmationPending p = new ConfirmationPending(token, actorId, operation, targetId, currency.id(), gross, fee,
                tax, net, action,
                System.currentTimeMillis() + timeoutSeconds * 1000L);
        pendingByActor.put(actorId, p);
        return p;
    }

    public ConfirmationPending get(UUID actorId) {
        ConfirmationPending p = pendingByActor.get(actorId);
        if (p == null) {
            return null;
        }
        if (System.currentTimeMillis() > p.expiresAt) {
            pendingByActor.remove(actorId);
            return null;
        }
        return p;
    }

    public boolean confirm(UUID actorId) {
        ConfirmationPending p = pendingByActor.get(actorId);
        if (p == null) {
            return false;
        }
        pendingByActor.remove(actorId);
        try {
            p.action.run();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void cancel(UUID actorId) {
        pendingByActor.remove(actorId);
    }
}

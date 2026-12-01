package su.nightexpress.sunlight.moduleImpl.economy.impl;

public record TransactionRecord(
        String id,
        long timestamp,
        String serverId,
        TransactionType type,
        String actorId,
        String actorName,
        String sourceId,
        String targetId,
        String currencyId,
        double gross,
        double fee,
        double tax,
        double net,
        String status,
        String reason
) {
    public static TransactionRecord of(String id, String serverId, TransactionType type, String actorId, String actorName,
                                       String sourceId, String targetId, String currencyId,
                                       double gross, double fee, double tax, double net, String status, String reason) {
        return new TransactionRecord(id, System.currentTimeMillis(), serverId, type,
                actorId, actorName, sourceId, targetId, currencyId, gross, fee, tax, net, status, reason == null ? "" : reason);
    }
}

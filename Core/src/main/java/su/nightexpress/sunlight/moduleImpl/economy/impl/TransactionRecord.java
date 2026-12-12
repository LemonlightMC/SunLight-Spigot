package su.nightexpress.sunlight.moduleImpl.economy.impl;

import com.google.gson.annotations.JsonAdapter;
import su.nightexpress.sunlight.data.serialize.InstantSerializer;

import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;

public record TransactionRecord(
                String id,
                @JsonAdapter(InstantSerializer.class) Instant timestamp,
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
                String reason) {

        public static TransactionRecord of(final String serverId, final TransactionType type,
                        final String actorId, final String actorName,
                        final String sourceId, final String targetId, final String currencyId,
                        final double gross, final double fee, final double tax, final double net, final String status,
                        final String reason) {
                return new TransactionRecord(UUID.randomUUID().toString(), Instant.now(), serverId, type,
                                actorId, actorName, sourceId, targetId, currencyId, gross, fee, tax, net, status,
                                reason == null ? "" : reason);
        }

        public static Comparator<TransactionRecord> comparator() {
                return (o1, o2) -> o1.timestamp().compareTo(o2.timestamp());
        }

        public static Comparator<TransactionRecord> comparatorReversed() {
                return (o1, o2) -> o2.timestamp().compareTo(o1.timestamp());
        }
}

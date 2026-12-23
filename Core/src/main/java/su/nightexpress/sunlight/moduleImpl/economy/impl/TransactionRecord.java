package su.nightexpress.sunlight.moduleImpl.economy.impl;

import com.google.gson.annotations.JsonAdapter;
import su.nightexpress.sunlight.data.serialize.InstantSerializer;

import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;

public record TransactionRecord(
                UUID id,
                @JsonAdapter(InstantSerializer.class) Instant timestamp,
                String serverId,
                TransactionType type,
                UUID sourceId,
                String sourceName,
                UUID targetId,
                String targetName,
                String currencyId,
                double gross,
                double fee,
                double tax,
                double net,
                boolean success,
                String reason) {

        public static TransactionRecord of(final String serverId, final TransactionType type,
                        final UUID sourceId, final String sourceName, final UUID targetId,
                        final String targetName, final String currencyId,
                        final double gross, final double fee, final double tax, final double net, final boolean success,
                        final String reason) {
                return new TransactionRecord(UUID.randomUUID(), Instant.now(), serverId, type, sourceId,
                                sourceName, targetId, targetName,
                                currencyId, gross, fee, tax, net, success,
                                reason == null ? "" : reason);
        }

        public static Comparator<TransactionRecord> comparator() {
                return (o1, o2) -> o1.timestamp().compareTo(o2.timestamp());
        }

        public static Comparator<TransactionRecord> comparatorReversed() {
                return (o1, o2) -> o2.timestamp().compareTo(o1.timestamp());
        }
}

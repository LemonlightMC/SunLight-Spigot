package su.nightexpress.sunlight.moduleImpl.economy.impl;

import com.google.gson.annotations.JsonAdapter;
import su.nightexpress.sunlight.data.serialize.InstantSerializer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;

public record TransactionRecord(
        UUID id,
        @JsonAdapter(InstantSerializer.class) Instant timestamp,
        String server,
        TransactionType type,
        String currencyId,
        UUID fromId,
        String fromName,
        UUID toId,
        String toName,
        BigDecimal gross,
        BigDecimal fee,
        BigDecimal tax,
        BigDecimal net,
        String note) {

    public TransactionRecord {
        note = note == null ? "" : note;
        server = server == null ? "" : server;
        currencyId = currencyId == null ? "" : currencyId;
        fromName = fromName == null ? "" : fromName;
        toName = toName == null ? "" : toName;
        gross = gross == null ? BigDecimal.ZERO : gross;
        fee = fee == null ? BigDecimal.ZERO : fee;
        tax = tax == null ? BigDecimal.ZERO : tax;
        net = net == null ? BigDecimal.ZERO : net;
    }

    public static TransactionRecord of(final String server, final TransactionType type,
            final UUID fromId, final String fromName,
            final UUID toId, final String toName,
            final String currencyId,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net,
            final String note) {
        return new TransactionRecord(UUID.randomUUID(), Instant.now(), server, type, currencyId,
                fromId, fromName, toId, toName, gross, fee, tax, net, note);
    }

    public static Comparator<TransactionRecord> comparator() {
        return (a, b) -> {
            if (a == null) {
                return (b == null) ? 0 : 1;
            } else if (b == null) {
                return -1;
            } else {
                return a.timestamp().compareTo(b.timestamp());
            }
        };
    }

    public static Comparator<TransactionRecord> comparatorReversed() {
        return (b, a) -> {
            if (a == null) {
                return (b == null) ? 0 : 1;
            } else if (b == null) {
                return -1;
            } else {
                return a.timestamp().compareTo(b.timestamp());
            }
        };
    }
}

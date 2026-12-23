package su.nightexpress.sunlight.moduleImpl.economy.service;

import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyTransactionEvent;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.Bukkit;

public class TransactionLogger {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private final Path file;
    private final EconomyModule module;
    private final String serverId;
    private final Map<UUID, Deque<Long>> rapidByActor = new ConcurrentHashMap<>();

    public TransactionLogger(final EconomyModule module, final Path file) {
        this.file = file;
        this.module = module;
        this.serverId = module.settings().serverId();
    }

    public synchronized void log(final TransactionRecord r) {
        try {
            Files.createDirectories(file.getParent());
            final String line = String.format(
                    "%s | %s | %s | %s | actor=%s(%s) src=%s tgt=%s cur=%s gross=%.4f fee=%.4f tax=%.4f net=%.4f reason=%s%n",
                    FMT.format(r.timestamp()),
                    r.serverId(), r.id(), r.type(),
                    safe(r.sourceName()), safe(r.serverId()), safe(r.sourceId().toString()),
                    safe(r.targetId().toString()),
                    safe(r.currencyId()), r.gross(), r.fee(), r.tax(), r.net(),
                    safe(r.reason()).replace('\n', ' '));
            Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (final IOException ignored) {
        }
    }

    private String safe(final String s) {
        return s == null ? "" : s;
    }

    public synchronized UUID handleRecord(TransactionRecord record) {
        module.dataManager().appendHistory(record);
        if (module.settings().isLoggingEnabled()) {
            log(record);
        }
        checkAlerts(record);
        final EconomyTransactionEvent event = new EconomyTransactionEvent(false, record);
        if (Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTaskAsynchronously(this.module.plugin(),
                    () -> Bukkit.getPluginManager().callEvent(event));
        } else {
            Bukkit.getPluginManager().callEvent(event);
        }
        return record.id();
    }

    public synchronized UUID recordSuccess(final TransactionType type, final UUID from, final String fromName,
            final UUID to, final String toName,
            final Currency currency,
            final double gross, final double feeAmt, final double tax, final double net,
            final String reason) {
        final TransactionRecord record = TransactionRecord.of(
                serverId, type,
                from, fromName, to, toName,
                currency.id(), gross, feeAmt, tax, net, true, reason);
        return handleRecord(record);
    }

    public synchronized UUID recordSuccess(final TransactionType type, final EconomyAccount from,
            final EconomyAccount to,
            final Currency currency,
            final double gross, final double feeAmt, final double tax, final double net,
            final String reason) {
        final TransactionRecord record = TransactionRecord.of(
                serverId, type,
                from == null ? null : from.id(),
                from == null ? null : from.name(),
                to == null ? null : to.id(),
                to == null ? null : to.name(),
                currency.id(), gross, feeAmt, tax, net, true, reason);
        return handleRecord(record);
    }

    private void checkAlerts(final TransactionRecord record) {
        final double large = module.settings().alertLargeAmount();
        if (large > 0D && record.gross() >= large) {
            module.plugin()
                    .warn("[Economy][Alert] Large transaction " + record.id() + " type=" + record.type() + " actor="
                            + record.sourceId() + " gross=" + record.gross() + " " + record.currencyId());
        }
        try {
            final int n = module.settings().alertRapidCount();
            final int win = module.settings().alertRapidWindowSeconds();
            if (n > 0 && win > 0
                    && (record.type() == TransactionType.PAY || record.type() == TransactionType.EXCHANGE
                            || record.type() == TransactionType.BANK_WITHDRAW)) {
                final Deque<Long> dq = rapidByActor.computeIfAbsent(record.sourceId(), k -> new ArrayDeque<>());
                final long now = System.currentTimeMillis();
                dq.addLast(now);
                while (!dq.isEmpty() && now - dq.peekFirst() > win * 1000L) {
                    dq.removeFirst();
                }
                if (dq.size() >= n) {
                    module.plugin()
                            .warn("[Economy][Alert] Rapid activity by " + record.sourceName() + " (" + dq.size()
                                    + " ops in " + win + "s)");
                }
            }
        } catch (final Exception ignored) {
        }
    }
}

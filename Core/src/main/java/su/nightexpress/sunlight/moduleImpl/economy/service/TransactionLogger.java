package su.nightexpress.sunlight.moduleImpl.economy.service;

import java.math.BigDecimal;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyTransactionEvent;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import org.bukkit.Bukkit;

public class TransactionLogger {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private final EconomyModule module;
    private Path file;
    private String serverId;
    private boolean loggingEnabled;
    private BigDecimal alertLargeAmount;
    private int alertRapidCount;
    private int alertRapidWindowSeconds;

    // Single thread: file writes and alerts stay in commit order, never on the
    // calling (main) thread.
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        final Thread thread = new Thread(runnable, "SunLight-Economy-Logger");
        thread.setDaemon(true);
        return thread;
    });
    private BufferedWriter writer;
    private final Map<UUID, Deque<Long>> rapidByActor = new ConcurrentHashMap<>();

    public TransactionLogger(final EconomyModule module) {
        this.module = module;
    }

    public void reload(final Path root) {
        this.file = root.resolve(module.settings().logFileName());
        this.serverId = module.settings().serverId();
        this.loggingEnabled = module.settings().isLoggingEnabled();
        this.alertLargeAmount = module.settings().alertLargeAmount();
        this.alertRapidCount = module.settings().alertRapidCount();
        this.alertRapidWindowSeconds = module.settings().alertRapidWindowSeconds();
        rapidByActor.clear();
        try {
            writer.close();
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            if (loggingEnabled) {
                writer = new BufferedWriter(new FileWriter(file.toFile(), true));
            }
        } catch (final Exception ex) {
            module.plugin().warn("[Economy] Failed to create transaction log: " + ex.getMessage());
        }
    }

    /**
     * Flushes queued log writes. Call during module unload before saving accounts.
     */
    public void shutdown() {
        try {
            writer.close();
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (final InterruptedException ex) {
                Thread.currentThread().interrupt();
                executor.shutdownNow();
            }
        } catch (final Exception ex) {
            module.plugin().warn("[Economy] Failed to shutdown Transaction Logger: " + ex.getMessage());
        }
    }

    private void writeRecord(final TransactionRecord r) {
        try {
            final String line = String.format(
                    "%s | %s | %s | %s | actor=%s(%s) src=%s tgt=%s cur=%s gross=%.4f fee=%.4f tax=%.4f net=%.4f reason=%s%n",
                    FMT.format(r.timestamp()),
                    r.serverId(), r.id(), r.type(),
                    safe(r.sourceName()), safe(r.serverId()), safe(r.sourceId() == null ? "" : r.sourceId().toString()),
                    safe(r.targetId() == null ? "" : r.targetId().toString()),
                    safe(r.currencyId()), r.gross(), r.fee(), r.tax(), r.net(),
                    safe(r.reason()).replace('\n', ' '));
            writer.write(line, 0, line.length());
        } catch (final IOException ex) {
            module.plugin().warn("[Economy] Failed to write transaction log: " + ex.getMessage());
        }
    }

    private String safe(final String s) {
        return s == null ? "" : s;
    }

    public void forceSubmit(final TransactionRecord r) {
        try {
            executor.execute(() -> this.writeRecord(r));
        } catch (final RejectedExecutionException ignored) {
            // Logger already shut down during module unload; DB history is the durable
            // record.
        }
    }

    public UUID submit(final TransactionRecord record) {
        module.dataManager().appendHistory(record);
        try {
            executor.execute(() -> {
                if (loggingEnabled) {
                    this.writeRecord(record);
                }
                this.checkAlerts(record);
                Bukkit.getPluginManager().callEvent(new EconomyTransactionEvent(false, record));
            });
        } catch (final RejectedExecutionException ignored) {
            // Logger already shut down during module unload; DB history is the durable
            // record.
        }
        return record.id();
    }

    public UUID recordSuccess(final TransactionType type, final UUID from, final String fromName,
            final UUID to, final String toName,
            final Currency currency,
            final BigDecimal gross, final BigDecimal feeAmt, final BigDecimal tax, final BigDecimal net,
            final String reason) {
        final TransactionRecord record = TransactionRecord.of(
                serverId, type,
                from, fromName, to, toName,
                currency.id(), gross, feeAmt, tax, net, true, reason);
        return submit(record);
    }

    public UUID recordSuccess(final TransactionType type, final EconomyAccount from,
            final EconomyAccount to,
            final Currency currency,
            final BigDecimal gross, final BigDecimal feeAmt, final BigDecimal tax, final BigDecimal net,
            final String reason) {
        final TransactionRecord record = TransactionRecord.of(
                serverId, type,
                from == null ? null : from.id(),
                from == null ? null : from.name(),
                to == null ? null : to.id(),
                to == null ? null : to.name(),
                currency.id(), gross, feeAmt, tax, net, true, reason);
        return submit(record);
    }

    private void checkAlerts(final TransactionRecord record) {
        if (alertLargeAmount != null && alertLargeAmount.signum() > 0
                && record.gross() != null && record.gross().compareTo(alertLargeAmount) >= 0) {
            module.plugin()
                    .warn("[Economy][Alert] Large transaction " + record.id() + " type=" + record.type() + " actor="
                            + record.sourceId() + " gross=" + record.gross() + " " + record.currencyId());
        }
        try {
            if (alertRapidCount <= 0 || alertRapidWindowSeconds <= 0 || record.sourceId() == null
                    || !record.type().shouldAlert) {
                return;
            }
            final Deque<Long> dq = rapidByActor.computeIfAbsent(record.sourceId(), k -> new ArrayDeque<>());
            final long now = System.currentTimeMillis();
            dq.addLast(now);
            while (!dq.isEmpty() && now - dq.peekFirst() > alertRapidWindowSeconds * 1000L) {
                dq.removeFirst();
            }
            if (dq.isEmpty()) {
                rapidByActor.remove(record.sourceId(), dq);
            } else if (dq.size() >= alertRapidCount) {
                module.plugin()
                        .warn("[Economy][Alert] Rapid activity by " + record.sourceName() + " (" + dq.size()
                                + " ops in " + alertRapidWindowSeconds + "s)");
            }
            if (dq.isEmpty()) {
                rapidByActor.remove(record.sourceId(), dq);
            }
        } catch (final Exception ignored) {
        }
    }

}

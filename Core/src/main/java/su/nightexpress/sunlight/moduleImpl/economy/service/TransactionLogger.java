package su.nightexpress.sunlight.moduleImpl.economy.service;

import org.bukkit.Bukkit;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.event.EconomyTransactionEvent;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

public class TransactionLogger {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final EconomyModule module;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        final Thread thread = new Thread(runnable, "SunLight-Economy-Logger");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<UUID, Deque<Long>> rapidByActor = new ConcurrentHashMap<>();

    private Path file;
    private String serverId;
    private boolean loggingEnabled;
    private BigDecimal alertLargeAmount;
    private int alertRapidCount;
    private int alertRapidWindowSeconds;
    private BufferedWriter writer;

    public TransactionLogger(final EconomyModule module) {
        this.module = module;
    }

    public void reload(final Path root) {
        this.file = root.resolve(this.module.settings().logFileName());
        this.serverId = this.module.settings().serverId();
        this.loggingEnabled = this.module.settings().isLoggingEnabled();
        this.alertLargeAmount = this.module.settings().alertLargeAmount();
        this.alertRapidCount = this.module.settings().alertRapidCount();
        this.alertRapidWindowSeconds = this.module.settings().alertRapidWindowSeconds();
        this.rapidByActor.clear();
        this.openWriter();
    }

    private synchronized void openWriter() {
        closeWriterQuietly();
        if (this.file == null) {
            return;
        }
        try {
            if (this.file.getParent() != null) {
                Files.createDirectories(this.file.getParent());
            }
            this.writer = Files.newBufferedWriter(this.file,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.APPEND);
        } catch (final Exception ex) {
            this.writer = null;
            this.module.plugin().warn("[Economy] Failed to prepare transaction log: " + ex.getMessage());
        }
    }

    private synchronized void closeWriterQuietly() {
        if (this.writer == null) {
            return;
        }
        try {
            this.writer.flush();
        } catch (final Exception ignored) {
        }
        try {
            this.writer.close();
        } catch (final Exception ignored) {
        } finally {
            this.writer = null;
        }
    }

    public void shutdown() {
        this.executor.shutdown();
        try {
            if (!this.executor.awaitTermination(5, TimeUnit.SECONDS)) {
                this.executor.shutdownNow();
            }
        } catch (final InterruptedException ex) {
            Thread.currentThread().interrupt();
            this.executor.shutdownNow();
        }
        closeWriterQuietly();
    }

    public UUID recordSuccess(final TransactionType type,
            final UUID fromId, final String fromName,
            final UUID toId, final String toName,
            final Currency currency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net,
            final String note) {
        final String currencyId = currency == null ? "" : currency.id();
        final TransactionRecord record = TransactionRecord.of(
                this.serverId, type,
                fromId, fromName,
                toId, toName,
                currencyId, gross, fee, tax, net, note);
        return this.submit(record);
    }

    public UUID recordSuccess(final TransactionType type,
            final EconomyAccount from, final EconomyAccount to,
            final Currency currency,
            final BigDecimal gross, final BigDecimal fee, final BigDecimal tax, final BigDecimal net,
            final String note) {
        return this.recordSuccess(type,
                from == null ? null : from.id(),
                from == null ? "" : from.name(),
                to == null ? null : to.id(),
                to == null ? "" : to.name(),
                currency, gross, fee, tax, net, note);
    }

    public UUID submit(final TransactionRecord record) {
        if (record == null) {
            return null;
        }

        this.module.dataManager().insertTransaction(record);
        try {
            this.executor.execute(() -> {
                if (this.loggingEnabled) {
                    this.writeRecord(record);
                }
                this.checkAlerts(record);
                if (Bukkit.isPrimaryThread()) {
                    Bukkit.getPluginManager().callEvent(new EconomyTransactionEvent(record));
                } else {
                    this.module.plugin()
                            .runTask(() -> Bukkit.getPluginManager().callEvent(new EconomyTransactionEvent(record)));
                }
            });
        } catch (final RejectedExecutionException ignored) {
            // Shutdown: DB insert was already requested; skip side effects.
        }
        return record.id();
    }

    private synchronized void writeRecord(final TransactionRecord record) {
        if (this.file == null) {
            return;
        }
        if (this.writer == null) {
            this.openWriter();
            if (this.writer == null) {
                return;
            }
        }
        final String line = String.format(
                "%s | %s | %s | %s | currency=%s | from=%s(%s) | to=%s(%s) | gross=%s | fee=%s | tax=%s | net=%s | note=%s%n",
                FMT.format(record.timestamp() == null ? java.time.Instant.now() : record.timestamp()),
                safe(record.server()),
                record.id(),
                record.type() == null ? TransactionType.OTHER.name() : record.type().name(),
                safe(record.currencyId()),
                safe(record.fromName()), safe(record.fromId() == null ? "" : record.fromId().toString()),
                safe(record.toName()), safe(record.toId() == null ? "" : record.toId().toString()),
                toPlain(record.gross()),
                toPlain(record.fee()),
                toPlain(record.tax()),
                toPlain(record.net()),
                safe(record.note()).replace('\n', ' ').replace('\r', ' '));
        try {
            this.writer.write(line);
            this.writer.flush();
        } catch (final IOException ex) {
            this.module.plugin().warn("[Economy] Failed to write transaction log: " + ex.getMessage());
            this.closeWriterQuietly();
        }
    }

    private void checkAlerts(final TransactionRecord record) {
        if (record == null) {
            return;
        }

        if (this.alertLargeAmount != null && this.alertLargeAmount.signum() > 0
                && record.gross() != null && record.gross().compareTo(this.alertLargeAmount) >= 0) {
            this.module.plugin().warn("[Economy][Alert] Large transaction " + record.id()
                    + " type=" + record.type()
                    + " from=" + safe(record.fromName()) + "(" + record.fromId() + ")"
                    + " to=" + safe(record.toName()) + "(" + record.toId() + ")"
                    + " gross=" + toPlain(record.gross()) + " " + safe(record.currencyId()));
        }

        if (this.alertRapidCount <= 0 || this.alertRapidWindowSeconds <= 0 || record.fromId() == null) {
            return;
        }
        if (record.type() == null || !record.type().isAlertable()) {
            return;
        }

        final Deque<Long> deque = this.rapidByActor.computeIfAbsent(record.fromId(), key -> new ArrayDeque<>());
        final long now = System.currentTimeMillis();
        synchronized (deque) {
            deque.addLast(now);
            while (!deque.isEmpty() && now - deque.peekFirst() > this.alertRapidWindowSeconds * 1000L) {
                deque.removeFirst();
            }
            if (deque.size() >= this.alertRapidCount) {
                this.module.plugin().warn("[Economy][Alert] Rapid activity by " + safe(record.fromName())
                        + " (" + deque.size() + " ops in " + this.alertRapidWindowSeconds + "s)");
            }
            if (deque.isEmpty()) {
                this.rapidByActor.remove(record.fromId(), deque);
            }
        }
    }

    private static String safe(final String value) {
        return value == null ? "" : value;
    }

    private static String toPlain(final BigDecimal value) {
        if (value == null) {
            return "0";
        }
        final BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() < 0) {
            return stripped.setScale(0).toPlainString();
        }
        return stripped.toPlainString();
    }
}

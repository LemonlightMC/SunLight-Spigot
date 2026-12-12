package su.nightexpress.sunlight.moduleImpl.economy.service;

import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class TransactionLogger {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private final Path file;

    public TransactionLogger(final Path file) {
        this.file = file;
    }

    public synchronized void log(final TransactionRecord r) {
        try {
            Files.createDirectories(file.getParent());
            final String line = String.format(
                    "%s | %s | %s | %s | actor=%s(%s) src=%s tgt=%s cur=%s gross=%.4f fee=%.4f tax=%.4f net=%.4f status=%s reason=%s%n",
                    FMT.format(r.timestamp()),
                    r.serverId(), r.id(), r.type(),
                    safe(r.actorName()), safe(r.actorId()), safe(r.sourceId()), safe(r.targetId()),
                    safe(r.currencyId()), r.gross(), r.fee(), r.tax(), r.net(), safe(r.status()),
                    safe(r.reason()).replace('\n', ' '));
            Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (final IOException ignored) {
        }
    }

    private String safe(final String s) {
        return s == null ? "" : s;
    }
}

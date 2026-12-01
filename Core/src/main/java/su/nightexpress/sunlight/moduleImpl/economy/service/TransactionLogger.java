package su.nightexpress.sunlight.moduleImpl.economy.service;

import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class TransactionLogger {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());
    private final Path file;

    public TransactionLogger(Path file) {
        this.file = file;
    }

    public synchronized void log(TransactionRecord r) {
        try {
            Files.createDirectories(file.getParent());
            String line = String.format("%s | %s | %s | %s | actor=%s(%s) src=%s tgt=%s cur=%s gross=%.4f fee=%.4f tax=%.4f net=%.4f status=%s reason=%s%n",
                    FMT.format(Instant.ofEpochMilli(r.timestamp())),
                    r.serverId(), r.id(), r.type(),
                    safe(r.actorName()), safe(r.actorId()), safe(r.sourceId()), safe(r.targetId()),
                    safe(r.currencyId()), r.gross(), r.fee(), r.tax(), r.net(), safe(r.status()), safe(r.reason()).replace('\n',' '));
            Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }

    private String safe(String s) { return s == null ? "" : s; }
}

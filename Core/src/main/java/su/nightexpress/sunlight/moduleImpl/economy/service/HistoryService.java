package su.nightexpress.sunlight.moduleImpl.economy.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;

import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.utils.Utils;

public class HistoryService {

    private static final int MAX_PAGES = 100;

    private final EconomyModule module;
    private final int pageSize;

    public HistoryService(final EconomyModule module, final int pageSize) {
        this.module = module;
        this.pageSize = Math.max(1, pageSize);
    }

    public static final class HistoryPage {
        private final List<TransactionRecord> records;
        private final int page;
        private final int pages;
        private final int total;

        public HistoryPage(final List<TransactionRecord> records, final int page, final int pages, final int total) {
            this.records = records == null ? Collections.emptyList() : List.copyOf(records);
            this.page = Math.max(1, page);
            this.pages = Math.max(1, pages);
            this.total = Math.max(0, total);
        }

        public List<TransactionRecord> records() {
            return records;
        }

        public int page() {
            return page;
        }

        public int pages() {
            return pages;
        }

        public int total() {
            return total;
        }

        public int pageCount() {
            return pages;
        }

        public int recordCount() {
            return total;
        }

        public boolean isEmpty() {
            return records.isEmpty();
        }

        public boolean hasRecords() {
            return !records.isEmpty();
        }
    }

    public HistoryPage getPage(final UUID playerId, final int page) {
        return getPage(playerId, page, this.pageSize, null, null, null, null);
    }

    public HistoryPage getPage(final UUID playerId, final int page, final String currency,
            final UUID payer, final UUID receiver, final String bank) {
        return getPage(playerId, page, this.pageSize, currency, bank, payer, receiver);
    }

    public HistoryPage getPage(final UUID playerId, final int page, final int size,
            final String currency, final String bank, final UUID payer, final UUID receiver) {
        final int safeSize = Math.max(1, size);
        final Predicate<TransactionRecord> filter = createHistoryFilter(currency, bank, payer, receiver);
        final List<TransactionRecord> filtered = module.dataManager().getHistoryForPlayer(playerId).stream()
                .filter(filter)
                .sorted(TransactionRecord.comparatorReversed())
                .toList();

        final int total = filtered.size();
        final int pages = Math.min(MAX_PAGES, Math.max(1, (total + safeSize - 1) / safeSize));
        final int safePage = Math.min(Math.max(1, page), pages);
        final int from = Math.max(0, (safePage - 1) * safeSize);
        final int to = Math.min(total, from + safeSize);
        final List<TransactionRecord> pageRecords = from >= to ? Collections.emptyList() : filtered.subList(from, to);
        return new HistoryPage(pageRecords, safePage, pages, total);
    }

    public HistoryPage history(final UUID playerId) {
        return getPage(playerId, 1);
    }

    public HistoryPage history(final UUID playerId, final String currency, final UUID payer, final UUID receiver) {
        return getPage(playerId, 1, currency, payer, receiver, null);
    }

    public HistoryPage history(final UUID playerId, final String currency,
            final UUID payer, final UUID receiver, final String bank) {
        return getPage(playerId, 1, currency, payer, receiver, bank);
    }

    public List<TransactionRecord> historyRecords() {
        final List<TransactionRecord> records = module.dataManager().getHistory();
        records.sort(TransactionRecord.comparatorReversed());
        return records;
    }

    public List<TransactionRecord> historyRecords(final int page, final int pageSize) {
        final List<TransactionRecord> records = historyRecords();
        final int safeSize = Math.max(1, pageSize);
        final int from = Math.max(0, (Math.max(1, page) - 1) * safeSize);
        final int to = Math.min(records.size(), from + safeSize);
        if (from >= to) {
            return List.of();
        }
        return records.subList(from, to);
    }

    public Predicate<TransactionRecord> createHistoryFilter(final String currency,
            final String bank,
            final UUID payer,
            final UUID receiver) {
        final String currencyId = Currency.prepare(currency);
        final String bankId = Utils.prepareLowercase(bank);
        final String payerId = payer == null ? null : payer.toString();
        final String receiverId = receiver == null ? null : receiver.toString();
        return record -> matchesHistoryFilters(record, currencyId, bankId, payerId, receiverId);
    }

    private boolean matchesHistoryFilters(final TransactionRecord record, final String currency, final String bank,
            final String payerId, final String receiverId) {
        if (record == null) {
            return false;
        }
        if (currency != null && !currency.isBlank()) {
            if (record.currencyId() == null || !record.currencyId().equalsIgnoreCase(currency)) {
                return false;
            }
        }
        if (bank != null && !bank.isBlank()) {
            final String needle = "bank:" + bank;
            final String src = record.sourceId() == null ? "" : record.sourceId().toLowerCase(Locale.ROOT);
            final String tgt = record.targetId() == null ? "" : record.targetId().toLowerCase(Locale.ROOT);
            if (!src.equals(needle) && !tgt.equals(needle) && !src.contains(bank) && !tgt.contains(bank)) {
                return false;
            }
        }
        if (payerId != null && !payerId.isBlank()) {
            if (record.sourceId() == null || !record.sourceId().equalsIgnoreCase(payerId)) {
                return false;
            }
        }
        if (receiverId != null && !receiverId.isBlank()) {
            if (record.targetId() == null || !record.targetId().equalsIgnoreCase(receiverId)) {
                return false;
            }
        }
        return true;
    }

    public List<TransactionRecord> filterHistory(final Predicate<TransactionRecord> base,
            final TransactionType type, final String currencyId, final String actor, final Long fromTs, final Long toTs,
            final Double minAmount) {
        final String actorNeedle = actor == null ? null : actor.toLowerCase(Locale.ROOT);
        return module.dataManager().getHistory().stream()
                .filter(base == null ? record -> true : base)
                .filter(record -> type == null || record.type() == type)
                .filter(record -> currencyId == null || currencyId.isBlank()
                        || (record.currencyId() != null && record.currencyId().equalsIgnoreCase(currencyId)))
                .filter(record -> actorNeedle == null
                        || (record.actorName() != null && record.actorName().toLowerCase(Locale.ROOT).equals(actorNeedle))
                        || (record.actorId() != null && record.actorId().equalsIgnoreCase(actor)))
                .filter(record -> fromTs == null || record.timestamp() == null || record.timestamp().toEpochMilli() >= fromTs)
                .filter(record -> toTs == null || record.timestamp() == null || record.timestamp().toEpochMilli() <= toTs)
                .filter(record -> minAmount == null || record.gross() >= minAmount)
                .sorted(TransactionRecord.comparatorReversed())
                .toList();
    }

    public int historyPages(final UUID playerId, final int pageSize) {
        return historyPages(playerId, pageSize, null, null, null, null);
    }

    public int historyPages(final UUID playerId, final int pageSize, final String currency, final String bank,
            final UUID payer, final UUID receiver) {
        final int safeSize = Math.max(1, pageSize);
        final Predicate<TransactionRecord> filter = createHistoryFilter(currency, bank, payer, receiver);
        int count = 0;
        for (final TransactionRecord record : module.dataManager().getHistoryForPlayer(playerId)) {
            if (filter.test(record)) {
                count++;
            }
        }
        return Math.min(MAX_PAGES, Math.max(1, (count + safeSize - 1) / safeSize));
    }

    public String exportHistoryCsv(final Predicate<TransactionRecord> filter) throws IOException {
        final Path out = module.plugin().getDataFolder().toPath().resolve("modules").resolve("economy").resolve("exports");
        Files.createDirectories(out);
        final String name = "history-"
                + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault()).format(Instant.now())
                + ".csv";
        final Path file = out.resolve(name);
        final StringBuilder sb = new StringBuilder();
        sb.append("id,timestamp,server,type,actorId,actorName,source,target,currency,gross,fee,tax,net,status,reason\n");
        for (final TransactionRecord r : filterHistory(filter == null ? rec -> true : filter, null, null, null, null, null, null)) {
            if (r == null) {
                continue;
            }
            sb.append(csv(r.id())).append(',')
                    .append(r.timestamp() == null ? 0L : r.timestamp().toEpochMilli()).append(',')
                    .append(csv(r.serverId())).append(',')
                    .append(csv(r.type() == null ? "" : r.type().name())).append(',')
                    .append(csv(r.actorId())).append(',')
                    .append(csv(r.actorName())).append(',')
                    .append(csv(r.sourceId())).append(',')
                    .append(csv(r.targetId())).append(',')
                    .append(csv(r.currencyId())).append(',')
                    .append(r.gross()).append(',')
                    .append(r.fee()).append(',')
                    .append(r.tax()).append(',')
                    .append(r.net()).append(',')
                    .append(csv(r.status())).append(',')
                    .append(csv(r.reason())).append('\n');
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        return file.toString();
    }

    private String csv(final String s) {
        if (s == null) {
            return "";
        }
        final String v = s.replace("\"", "\"\"");
        if (v.contains(",") || v.contains("\n") || v.contains("\r") || v.contains("\"")) {
            return "\"" + v + "\"";
        }
        return v;
    }
}

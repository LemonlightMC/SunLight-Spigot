package su.nightexpress.sunlight.moduleImpl.economy.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;
import su.nightexpress.sunlight.moduleImpl.economy.service.HistoryService.HistoryPage;
import su.nightexpress.sunlight.utils.Utils;

public class HistoryService {
    public EconomyModule module;
    private int pageSize;

    private static final int MAX_PAGES = 100;

    public HistoryService(final EconomyModule module, final int pageSize) {
        this.module = module;
        this.pageSize = pageSize;
    }

    public static class History {
        private final int recordCount;
        private final int pageCount;
        private final List<TransactionRecord> records;
        private HistoryPage[] pages;
        private int pageSize;

        public History(final List<TransactionRecord> records, final int pageSize) {
            this.recordCount = records.size();
            this.pageCount = Math.min(MAX_PAGES, Math.max(1, (records.size() + pageSize - 1) / pageSize));
            this.records = records;
        }

        public int recordCount() {
            return recordCount;
        }

        public int pageCount() {
            return pageCount;
        }

        public List<TransactionRecord> records() {
            return records;
        }

        public int pageSize() {
            return pageSize;
        }

        public boolean hasRecords() {
            return !records.isEmpty();
        }

        public boolean hasPages() {
            return pageCount > 0;
        }

        public List<TransactionRecord> pageRecords(final int idx) {
            if (records.isEmpty()) {
                return Collections.emptyList();
            }
            idx = Math.min(Math.max(1, idx), pageCount);
            final int from = Math.max(0, (idx - 1) * pageSize);
            final int to = Math.min(recordCount, from + pageSize);
            return records.subList(from, to);
        }

        public HistoryPage page(final int idx) {
            if (pages == null) {
                pages = new HistoryPage[pageCount];
            }
            idx = Math.min(Math.max(1, idx), pageCount);
            if (pages[idx] != null) {
                return pages[idx];
            }
            final int from = Math.max(0, (idx - 1) * pageSize);
            final int to = Math.min(recordCount, from + pageSize);
            final List<TransactionRecord> subRecords = from >= to ? List.of() : records.subList(from, to);
            final HistoryPage page = new HistoryPage(subRecords, idx, subRecords.size());
            pages[idx] = page;
            return page;
        }
    }

    public static record HistoryPage(List<TransactionRecord> records, int page, int count) {
    }

    public History resolvehistory(final UUID playerId, final String currency, final UUID payer, final UUID receiver,
            final String bank) {
        final List<TransactionRecord> filtered = module.dataManager().getHistoryForPlayer(playerId).stream()
                .filter(createHistoryFilter(currency, bank, payer, receiver))
                .sorted(TransactionRecord.comparatorReversed()).toList();
        return new History(filtered, pageSize);
    }

    public History history(final UUID playerId) {
        return resolvehistory(playerId, null, null, null, null);
    }

    public History history(final UUID playerId, final String currency, final UUID payer, final UUID receiver) {
        return resolvehistory(playerId, currency, payer, receiver, null);
    }

    public History history(final UUID playerId, final String currency,
            final UUID payer, final UUID receiver, final String bank) {
        return resolvehistory(playerId, currency, payer, receiver, bank);
    }

    public List<TransactionRecord> historyRecords() {
        return module.dataManager().getHistory();
    }

    public List<TransactionRecord> historyRecords(final int page, final int pageSize) {
        final List<TransactionRecord> records = module.dataManager().getHistory();
        records.sort(TransactionRecord.comparatorReversed());
        final int from = Math.max(0, (page - 1) * pageSize);
        final int to = Math.min(records.size(), from + pageSize);
        if (from >= to) {
            return List.of();
        }
        return records.subList(from, to);
    }

    public Predicate<TransactionRecord> createHistoryFilter(String currency,
            String bank,
            final UUID payer,
            final UUID receiver) {
        currency = Currency.prepare(currency);
        bank = Utils.prepareLowercase(bank);
        return record -> matchesHistoryFilters(record, currency, bank, payer, receiver);
    }

    private boolean matchesHistoryFilters(final TransactionRecord record, final String currency, final String bank,
            final UUID payer,
            final UUID receiver) {
        if (currency != null && (record.currencyId() == null || !record.currencyId().equalsIgnoreCase(currency))) {
            return false;
        }
        if (bank != null) {
            final String src = record.sourceId().toLowerCase(Locale.ROOT);
            final String tgt = record.targetId().toLowerCase(Locale.ROOT);
            if (!src.equals("bank:" + bank) && !tgt.equals("bank:" + bank) && !src.contains(bank)
                    && !tgt.contains(bank)) {
                return false;
            }
        }
        if (payer != null && !record.sourceId().equals(payer)) {
            return false;
        }
        if (receiver != null && !record.targetId().equals(receiver)) {
            return false;
        }
        return true;
    }

    public List<TransactionRecord> filterHistory(final Predicate<TransactionRecord> base,
            final TransactionType type, final String currencyId, final String actor, final Long fromTs, final Long toTs,
            final Double minAmount) {
        return module.dataManager().getHistory().stream()
                .filter(base == null ? record -> true : base)
                .filter(record -> type == null || record.type() == type)
                .filter(record -> currencyId == null || record.currencyId().equalsIgnoreCase(currencyId))
                .filter(record -> actor == null
                        || (record.actorName() != null && record.actorName().equalsIgnoreCase(actor))
                        || actor.equalsIgnoreCase(record.actorId()))
                .filter(record -> fromTs == null || record.timestamp() >= fromTs)
                .filter(record -> toTs == null || record.timestamp() <= toTs)
                .filter(record -> minAmount == null || record.gross() >= minAmount)
                .sorted(TransactionRecord.comparatorReversed())
                .toList();
    }

    public int historyPages(final UUID playerId, final int pageSize) {
        return historyPages(playerId, pageSize, null, null, null, null);
    }

    public int historyPages(final UUID playerId, final int pageSize, final String currency, final String bank,
            final UUID payer,
            final UUID receiver) {
        int count = 0;
        final Predicate<TransactionRecord> filter = createHistoryFilter(currency, bank, payer, receiver);
        for (final TransactionRecord record : module.dataManager().getHistoryForPlayer(playerId)) {
            if (filter.test(record)) {
                count++;
            }
        }
        return (int) Math.min(MAX_PAGES, Math.max(1, (count + pageSize - 1) / pageSize));
    }

    public String exportHistoryCsv(final java.util.function.Predicate<TransactionRecord> filter) throws IOException {
        final Path out = Path.of(module.plugin().getDataFolder().getParent(),
                module.plugin().getName(), "modules", "economy", "exports");
        Files.createDirectories(out);
        final String name = "history-"
                + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault()).format(Instant.now())
                + ".csv";
        final Path file = out.resolve(name);
        final StringBuilder sb = new StringBuilder();
        sb.append(
                "id,timestamp,server,type,actorId,actorName,source,target,currency,gross,fee,tax,net,status,reason\n");
        for (final TransactionRecord r : filterHistory(filter == null ? r -> true : filter, null, null, null, null,
                null,
                null)) {
            sb.append(csv(r.id())).append(',').append(r.timestamp()).append(',').append(csv(r.serverId())).append(',')
                    .append(csv(r.type().name())).append(',').append(csv(r.actorId())).append(',')
                    .append(csv(r.actorName())).append(',')
                    .append(csv(r.sourceId())).append(',').append(csv(r.targetId())).append(',')
                    .append(csv(r.currencyId())).append(',')
                    .append(r.gross()).append(',').append(r.fee()).append(',').append(r.tax()).append(',')
                    .append(r.net()).append(',')
                    .append(csv(r.status())).append(',').append(csv(r.reason())).append('\n');
        }
        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        return file.toString();
    }

    private String csv(final String s) {
        if (s == null)
            return "";
        final String v = s.replace("\"", "\"\"");
        if (v.contains(",") || v.contains("\n") || v.contains("\r") || v.contains("\""))
            return "\"" + v + "\"";
        return v;
    }

}

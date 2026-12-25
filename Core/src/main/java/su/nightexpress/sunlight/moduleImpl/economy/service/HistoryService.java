package su.nightexpress.sunlight.moduleImpl.economy.service;

import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class HistoryService {

    public static final int MAX_PAGES = 100;

    private final EconomyModule module;
    private int pageSize;

    public HistoryService(final EconomyModule module, final int pageSize) {
        this.module = module;
        this.pageSize = Math.max(1, pageSize);
    }

    public void reload(final int pageSize) {
        this.pageSize = Math.max(1, pageSize);
    }

    public int pageSize() {
        return this.pageSize;
    }

    public record Filter(
            UUID owner,
            String currencyId,
            UUID fromId,
            UUID toId,
            TransactionType type,
            boolean bankOnly) {

        public boolean matches(final TransactionRecord record) {
            if (currencyId != null && !currencyId.equalsIgnoreCase(record.currencyId())) {
                return false;
            }
            if (fromId != null && !fromId.equals(record.fromId())) {
                return false;
            }
            if (toId != null && !toId.equals(record.toId())) {
                return false;
            }
            if (type != null && record.type() != type) {
                return false;
            }
            if (bankOnly && (record.type() == null || !record.type().isBank())) {
                return false;
            }
            return true;
        }

        public static Filter forOwner(final UUID owner) {
            return new Filter(owner, null, null, null, null, false);
        }

        public Filter withCurrency(final String currencyId) {
            return new Filter(this.owner, currencyId, this.fromId, this.toId, this.type, this.bankOnly);
        }

        public Filter withFrom(final UUID fromId) {
            return new Filter(this.owner, this.currencyId, fromId, this.toId, this.type, this.bankOnly);
        }

        public Filter withTo(final UUID toId) {
            return new Filter(this.owner, this.currencyId, this.fromId, toId, this.type, this.bankOnly);
        }

        public Filter withType(final TransactionType type) {
            return new Filter(this.owner, this.currencyId, this.fromId, this.toId, type, this.bankOnly);
        }

        public Filter withBankOnly(final Boolean bankOnly) {
            return new Filter(this.owner, this.currencyId, this.fromId, this.toId, this.type, bankOnly);
        }
    }

    public static final class Page {
        private final List<TransactionRecord> records;
        private final int page;
        private final int pageCount;
        private final int recordCount;

        public Page(final List<TransactionRecord> records, final int page, final int pages, final int recordCount) {
            this.records = records == null ? List.of() : List.copyOf(records);
            this.page = Math.max(1, page);
            this.pageCount = Math.max(1, pages);
            this.recordCount = Math.max(0, recordCount);
        }

        public List<TransactionRecord> records() {
            return this.records;
        }

        public int page() {
            return this.page;
        }

        public int pageCount() {
            return this.pageCount;
        }

        public int recordCount() {
            return this.recordCount;
        }

        public boolean isEmpty() {
            return this.records.isEmpty();
        }
    }

    public Page query(final Filter filter, final int page) {
        return this.query(filter, page, this.pageSize);
    }

    public Page query(final Filter filter, int page, int pageSize) {
        pageSize = Math.max(1, pageSize);
        final List<TransactionRecord> filtered = this.filterRecords(filter);

        final int total = filtered.size();
        final int pages = Math.min(MAX_PAGES, Math.max(1, (total + pageSize - 1) / pageSize));
        page = Math.min(Math.max(1, page), pages);
        final int from = Math.max(0, (page - 1) * pageSize);
        final int to = Math.min(total, from + pageSize);

        final List<TransactionRecord> slice = from >= to ? List.of() : new ArrayList<>(filtered.subList(from, to));
        return new Page(slice, page, pages, total);
    }

    public List<TransactionRecord> filterRecords(final Filter filter) {
        if (filter == null) {
            return this.module.dataManager().getAllTransactions();
        }
        final List<TransactionRecord> source = filter.owner() == null
                ? this.module.dataManager().getAllTransactions()
                : this.module.dataManager().getPlayerTransactions(filter.owner());

        final List<TransactionRecord> out = new ArrayList<>();
        for (final TransactionRecord record : source) {
            if (record == null) {
                continue;
            }
            if (!filter.matches(record)) {
                continue;
            }
            out.add(record);
        }
        return out;
    }

    public String exportHistoryCsv() throws IOException {
        final Path out = this.module.plugin().getDataFolder().toPath().resolve("modules").resolve("economy")
                .resolve("exports");
        Files.createDirectories(out);

        final String name = "transactions-"
                + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault())
                        .format(java.time.Instant.now())
                + ".csv";
        final Path file = out.resolve(name);

        final StringBuilder sb = new StringBuilder();
        sb.append("id,timestamp,server,type,currency,from_id,from_name,to_id,to_name,gross,fee,tax,net,note\n");
        for (final TransactionRecord record : this.module.dataManager().getAllTransactions()) {
            if (record == null) {
                continue;
            }
            sb.append(csv(record.id() == null ? "" : record.id().toString())).append(',')
                    .append(record.timestamp() == null ? 0L : record.timestamp().toEpochMilli()).append(',')
                    .append(csv(record.server())).append(',')
                    .append(csv(record.type() == null ? "" : record.type().name())).append(',')
                    .append(csv(record.currencyId())).append(',')
                    .append(csv(record.fromId() == null ? "" : record.fromId().toString())).append(',')
                    .append(csv(record.fromName())).append(',')
                    .append(csv(record.toId() == null ? "" : record.toId().toString())).append(',')
                    .append(csv(record.toName())).append(',')
                    .append(csv(toPlain(record.gross()))).append(',')
                    .append(csv(toPlain(record.fee()))).append(',')
                    .append(csv(toPlain(record.tax()))).append(',')
                    .append(csv(toPlain(record.net()))).append(',')
                    .append(csv(record.note())).append('\n');
        }

        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        return file.toString();
    }

    private static String toPlain(final java.math.BigDecimal value) {
        if (value == null) {
            return "0";
        }
        final java.math.BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() < 0) {
            return stripped.setScale(0).toPlainString();
        }
        return stripped.toPlainString();
    }

    private static String csv(final String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        final String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\n") || escaped.contains("\r") || escaped.contains("\"")) {
            return '"' + escaped + '"';
        }
        return escaped;
    }
}

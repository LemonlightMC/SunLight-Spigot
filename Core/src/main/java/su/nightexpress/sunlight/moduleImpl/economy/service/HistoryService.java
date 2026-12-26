package su.nightexpress.sunlight.moduleImpl.economy.service;

import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;
import su.nightexpress.sunlight.moduleImpl.economy.data.EconomyDataManager;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
            int page,
            UUID owner,
            String currencyId,
            UUID fromId,
            UUID toId,
            TransactionType type,
            boolean bankOnly,
            Long fromTs,
            Long toTs) {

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
            final long ts = record.timestamp() == null ? 0L : record.timestamp().toEpochMilli();
            if (fromTs != null && ts < fromTs) {
                return false;
            }
            if (toTs != null && ts > toTs) {
                return false;
            }
            return true;
        }

        public static Filter forOwner(final UUID owner) {
            return new Filter(1, owner, null, null, null, null, false, null, null);
        }

        public Filter withPage(final int page) {
            return new Filter(page, this.owner, this.currencyId, this.fromId, this.toId, this.type, this.bankOnly,
                    this.fromTs,
                    this.toTs);
        }

        public Filter withCurrency(final String currencyId) {
            return new Filter(this.page, this.owner, currencyId, this.fromId, this.toId, this.type, this.bankOnly,
                    this.fromTs,
                    this.toTs);
        }

        public Filter withFrom(final UUID fromId) {
            return new Filter(this.page,
                    this.owner, this.currencyId, fromId, this.toId, this.type, this.bankOnly, this.fromTs,
                    this.toTs);
        }

        public Filter withTo(final UUID toId) {
            return new Filter(this.page,
                    this.owner, this.currencyId, this.fromId, toId, this.type, this.bankOnly, this.fromTs,
                    this.toTs);
        }

        public Filter withType(final TransactionType type) {
            return new Filter(this.page, this.owner, this.currencyId, this.fromId, this.toId, type, this.bankOnly,
                    this.fromTs,
                    this.toTs);
        }

        public Filter withBankOnly(final Boolean bankOnly) {
            return new Filter(this.page, this.owner, this.currencyId, this.fromId, this.toId, this.type,
                    bankOnly != null && bankOnly, this.fromTs, this.toTs);
        }

        public Filter withDateRange(final Long fromTs, final Long toTs) {
            return new Filter(this.page,
                    this.owner, this.currencyId, this.fromId, this.toId, this.type, this.bankOnly, fromTs,
                    toTs);
        }

        public boolean hasDateRange() {
            return this.fromTs != null || this.toTs != null;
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

        final EconomyDataManager.TransactionQuery query = toDataQuery(filter);
        final int total = this.module.dataManager().countTransactions(query);
        final int pages = Math.min(MAX_PAGES, Math.max(1, (total + pageSize - 1) / pageSize));
        page = Math.min(Math.max(1, page), pages);
        final int offset = Math.max(0, (page - 1) * pageSize);

        final List<TransactionRecord> slice = total == 0 ? List.of()
                : this.module.dataManager().queryTransactions(query, pageSize, offset);
        return new Page(slice, page, pages, slice.size());
    }

    private static EconomyDataManager.TransactionQuery toDataQuery(final Filter filter) {
        if (filter == null) {
            return new EconomyDataManager.TransactionQuery(null, null, null, null, null, false, null, null);
        }
        return new EconomyDataManager.TransactionQuery(filter.owner(), filter.currencyId(), filter.fromId(),
                filter.toId(), filter.type(), filter.bankOnly(), filter.fromTs(), filter.toTs());
    }

    public String exportHistoryCsv(final Filter filter) throws IOException {
        final Path out = this.module.plugin().getDataFolder().toPath().resolve("modules/economy/exports");
        Files.createDirectories(out);

        final String name = "transactions-"
                + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault())
                        .format(java.time.Instant.now())
                + ".csv";
        final Path file = out.resolve(name);
        final int batch = 1000;

        final EconomyDataManager.TransactionQuery query = toDataQuery(filter);
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write(
                    "id,timestamp,server,type,currency,from_id,from_name,to_id,to_name,gross,fee,tax,net,note\n");
            int offset = 0;
            while (true) {
                final List<TransactionRecord> records = this.module.dataManager().queryTransactions(query, batch,
                        offset);
                if (records.isEmpty()) {
                    break;
                }
                for (final TransactionRecord record : records) {
                    if (record == null) {
                        continue;
                    }
                    writeCsvRecord(writer, record);
                }
                if (records.size() < batch) {
                    break;
                }
                offset += records.size();
            }
        }

        return file.toString();
    }

    public String exportHistoryJson(final Filter filter) throws IOException {
        final Path out = this.module.plugin().getDataFolder().toPath().resolve("modules/economy/exports");
        Files.createDirectories(out);

        final String name = "transactions-"
                + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault())
                        .format(java.time.Instant.now())
                + ".json";
        final Path file = out.resolve(name);
        final int batch = 1000;

        final EconomyDataManager.TransactionQuery query = toDataQuery(filter);
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("[\n");
            int offset = 0;
            boolean firstJson = true;
            while (true) {
                final List<TransactionRecord> records = this.module.dataManager().queryTransactions(query, batch,
                        offset);
                if (records.isEmpty()) {
                    break;
                }
                for (final TransactionRecord record : records) {
                    if (record == null) {
                        continue;
                    }
                    if (!firstJson) {
                        writer.write(",\n");
                    }
                    writer.write(toJson(record));
                    firstJson = false;
                }
                if (records.size() < batch) {
                    break;
                }
                offset += records.size();
            }
            writer.write("\n]\n");
        }

        return file.toString();
    }

    private static void writeCsvRecord(final BufferedWriter writer, final TransactionRecord record) throws IOException {
        writer.write(csv(record.id() == null ? "" : record.id().toString()));
        writer.write(',');
        writer.write(String.valueOf(record.timestamp() == null ? 0L : record.timestamp().toEpochMilli()));
        writer.write(',');
        writer.write(csv(record.server()));
        writer.write(',');
        writer.write(csv(record.type() == null ? "" : record.type().name()));
        writer.write(',');
        writer.write(csv(record.currencyId()));
        writer.write(',');
        writer.write(csv(record.fromId() == null ? "" : record.fromId().toString()));
        writer.write(',');
        writer.write(csv(record.fromName()));
        writer.write(',');
        writer.write(csv(record.toId() == null ? "" : record.toId().toString()));
        writer.write(',');
        writer.write(csv(record.toName()));
        writer.write(',');
        writer.write(csv(toPlain(record.gross())));
        writer.write(',');
        writer.write(csv(toPlain(record.fee())));
        writer.write(',');
        writer.write(csv(toPlain(record.tax())));
        writer.write(',');
        writer.write(csv(toPlain(record.net())));
        writer.write(',');
        writer.write(csv(record.note()));
        writer.write('\n');
    }

    private static String toJson(final TransactionRecord record) {
        final StringBuilder sb = new StringBuilder();
        sb.append("  {");
        jsonField(sb, "id", record.id() == null ? "" : record.id().toString(), true);
        jsonNum(sb, "timestamp", record.timestamp() == null ? 0L : record.timestamp().toEpochMilli());
        jsonField(sb, "server", record.server(), false);
        jsonField(sb, "type", record.type() == null ? "" : record.type().name(), false);
        jsonField(sb, "currency", record.currencyId(), false);
        jsonField(sb, "fromId", record.fromId() == null ? "" : record.fromId().toString(), false);
        jsonField(sb, "fromName", record.fromName(), false);
        jsonField(sb, "toId", record.toId() == null ? "" : record.toId().toString(), false);
        jsonField(sb, "toName", record.toName(), false);
        jsonField(sb, "gross", toPlain(record.gross()), false);
        jsonField(sb, "fee", toPlain(record.fee()), false);
        jsonField(sb, "tax", toPlain(record.tax()), false);
        jsonField(sb, "net", toPlain(record.net()), false);
        jsonField(sb, "note", record.note(), false);
        sb.append('}');
        return sb.toString();
    }

    private static void jsonField(final StringBuilder sb, final String key, final String value, final boolean first) {
        if (!first)
            sb.append(',');
        sb.append('"').append(escapeJson(key)).append('"').append(':')
                .append('"').append(escapeJson(value == null ? "" : value)).append('"');
    }

    private static void jsonNum(final StringBuilder sb, final String key, final long value) {
        sb.append(',');
        sb.append('"').append(escapeJson(key)).append('"').append(':').append(value);
    }

    private static String escapeJson(final String value) {
        if (value == null || value.isEmpty())
            return "";
        final StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            final char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20)
                        sb.append(String.format("\\u%04x", (int) c));
                    else
                        sb.append(c);
                }
            }
        }
        return sb.toString();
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

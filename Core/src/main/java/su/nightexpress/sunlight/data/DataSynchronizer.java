package su.nightexpress.sunlight.data;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import su.nightexpress.nightcore.db.DatabaseConstants;
import su.nightexpress.nightcore.db.column.Column;

public class DataSynchronizer {

    public static final Column<Timestamp> LAST_UPDATED_TIME_COLUMN = Column.timestamp("last_modified").build();
    public static final Column<String> LAST_UPDATED_BY_COLUMN = Column.stringType("last_updated_by", 36)
            .defaultValue(DatabaseConstants.UNKNOWN_INSTANCE)
            .build();

    private static final String TRIGGER_TEMPLATE = """
            CREATE TRIGGER IF NOT EXISTS %s_before_%s
            BEFORE %s ON %s
            FOR EACH ROW
            BEGIN
                SET NEW.last_updated_by = IFNULL(%s, '%s');
            END;
            """;

    private final String serverInstanceId;
    private final DataHandler dataHandler;

    private final Map<String, Consumer<ResultSet>> synchronics;
    private final Map<String, Timestamp> lastSyncTimes;

    public DataSynchronizer(final String serverInstanceId, final DataHandler dataHandler) {
        this.serverInstanceId = serverInstanceId;
        this.dataHandler = dataHandler;
        this.synchronics = new ConcurrentHashMap<>();
        this.lastSyncTimes = new ConcurrentHashMap<>();
    }

    public void addTable(final String tableName, final Consumer<ResultSet> consumer) {
        this.dataHandler.runDb(c -> {
            if (!this.dataHandler.hasColumn(c, tableName, LAST_UPDATED_TIME_COLUMN.getName())) {
                this.dataHandler.executeUpdate(c,
                        "ALTER TABLE %s ADD COLUMN %s DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)"
                                .formatted(tableName,
                                        LAST_UPDATED_TIME_COLUMN.toSqlNameType(this.dataHandler.databaseType())));
            }

            if (!this.dataHandler.hasColumn(c, tableName, "last_updated_by")) {
                this.dataHandler.executeUpdate(c,
                        "ALTER TABLE %s ADD COLUMN %s"
                                .formatted(tableName,
                                        LAST_UPDATED_BY_COLUMN.toSqlWithDefault(this.dataHandler.databaseType())));
            }

            // Create BEFORE UPDATE & INSERT Triggers
            this.dataHandler.executeUpdate(c, TRIGGER_TEMPLATE
                    .formatted(tableName, "insert", "INSERT", tableName,
                            DatabaseConstants.SQL_VAR_SERVER_INSTANCE,
                            DatabaseConstants.UNKNOWN_INSTANCE));

            this.dataHandler.executeUpdate(c, TRIGGER_TEMPLATE
                    .formatted(tableName, "update", "UPDATE", tableName,
                            DatabaseConstants.SQL_VAR_SERVER_INSTANCE,
                            DatabaseConstants.UNKNOWN_INSTANCE));

            this.synchronics.put(tableName, consumer);
            this.lastSyncTimes.put(tableName, this.fetchMaxTimestamp(c, tableName));
        }).exceptionally(throwable -> {
            this.dataHandler.plugin().error("[DB] Failed to register sync table '" + tableName + "': " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }

    public void syncAll() {
        this.synchronics.forEach(this::syncTable);
    }

    private Timestamp fetchMaxTimestamp(final Connection c, final String table) {
        final String sql = "SELECT MAX(%s) FROM %s"
                .formatted(LAST_UPDATED_TIME_COLUMN.getName(), table);

        try (Statement statement = c.createStatement(); ResultSet resultSet = statement.executeQuery(sql)) {
            if (resultSet.next()) {
                final Timestamp maxValue = resultSet.getTimestamp(1);
                if (maxValue != null) {
                    return maxValue;
                }
            }
        } catch (final SQLException exception) {
            exception.printStackTrace();
        }

        return new Timestamp(0L);
    }

    public void syncTable(final String tableName, final Consumer<ResultSet> consumer) {
        final Timestamp lastTimestamp = this.lastSyncTimes.getOrDefault(tableName, new Timestamp(0L));
        final String query = "SELECT * FROM %s WHERE %s > ? AND %s != ? ORDER BY %s ASC"
                .formatted(tableName, LAST_UPDATED_TIME_COLUMN.getName(), LAST_UPDATED_BY_COLUMN.getName(), LAST_UPDATED_TIME_COLUMN.getName());

        this.dataHandler.runDbStatement(query, (connection, statement) -> {
            Timestamp highestTimestamp = lastTimestamp;

            statement.setTimestamp(1, lastTimestamp);
            statement.setString(2, this.serverInstanceId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    final Timestamp timestamp = LAST_UPDATED_TIME_COLUMN.read(resultSet).orElse(lastTimestamp);

                    try {
                        consumer.accept(resultSet);
                        if (timestamp.after(highestTimestamp)) {
                            highestTimestamp = timestamp;
                        }
                    } catch (final Exception exception) {
                        this.dataHandler.plugin().error("[DB] Failed to sync row from table '" + tableName + "': " + exception.getMessage());
                        exception.printStackTrace();
                        // Stop advancing past a failed row so it can be retried on the next sync pass.
                        break;
                    }
                }
            }

            this.lastSyncTimes.put(tableName, highestTimestamp);
        }).exceptionally(throwable -> {
            this.dataHandler.plugin().error("[DB] Failed to sync table '" + tableName + "': " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }
}

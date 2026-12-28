package su.nightexpress.sunlight.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import su.nightexpress.nightcore.bridge.scheduler.AdaptedTask;
import su.nightexpress.nightcore.db.DatabaseConstants;
import su.nightexpress.nightcore.db.column.Column;
import su.nightexpress.nightcore.db.config.DatabaseConfig;
import su.nightexpress.nightcore.db.config.DatabaseType;
import su.nightexpress.nightcore.db.statement.PropertyAccessor;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.statement.template.DeleteStatement;
import su.nightexpress.nightcore.db.statement.template.InsertStatement;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.nightcore.db.statement.template.UpdateStatement;
import su.nightexpress.nightcore.db.statement.type.BatchStatement;
import su.nightexpress.nightcore.db.statement.type.QueryStatement;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.nightcore.user.UserInfo;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.command.CommandKey;
import su.nightexpress.sunlight.data.SqlFunctions.ConnectionConsumer;
import su.nightexpress.sunlight.data.SqlFunctions.ConnectionFunction;
import su.nightexpress.sunlight.data.SqlFunctions.PreparedStatementConsumer;
import su.nightexpress.sunlight.data.SqlFunctions.PreparedStatementFunction;
import su.nightexpress.sunlight.data.SqlFunctions.StatementConsumer;
import su.nightexpress.sunlight.data.SqlFunctions.StatementFunction;
import su.nightexpress.sunlight.data.serialize.CommandKeySerializer;
import su.nightexpress.sunlight.data.serialize.EnumSetSerializer;
import su.nightexpress.sunlight.data.serialize.InstantSerializer;
import su.nightexpress.sunlight.data.serialize.UserInfoSerializer;
import su.nightexpress.sunlight.utils.Throwing.ThrowingRunnable;
import su.nightexpress.sunlight.utils.Throwing.ThrowingSupplier;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;

public class DataHandler {

    private static final SelectStatement<Boolean> ROW_LOOKUP = SelectStatement.builder(resultSet -> true).column("1")
            .build(); // SELECT 1 FROM ...

    public static final Gson GSON = new GsonBuilder()
            .enableComplexMapKeySerialization() // To trigger adapters for custom Map keys (used by commandCooldowns).
            .registerTypeAdapter(UserInfo.class, new UserInfoSerializer())
            .registerTypeAdapter(CommandKey.class, new CommandKeySerializer())
            .registerTypeAdapter(Instant.class, new InstantSerializer())
            .registerTypeHierarchyAdapter(java.util.EnumSet.class, new EnumSetSerializer())
            .create();

    protected final SunLightPlugin plugin;

    protected final DatabaseType databaseType;
    protected final DatabaseConfig config;
    protected final HikariConfig hikariConfig;

    protected final HikariDataSource dataSource;
    private volatile ExecutorService dbExecutor;
    protected final DataSynchronizer synchronizer;
    private volatile AdaptedTask syncTask;

    public DataHandler(final SunLightPlugin plugin) {
        this.plugin = plugin;
        this.config = DatabaseConfig.read(plugin);
        this.synchronizer = new DataSynchronizer(config.getServerId(), this);
        this.databaseType = config.getStorageType();

        this.hikariConfig = new HikariConfig();
        this.hikariConfig.setJdbcUrl(this.getJdbcUrl());
        this.hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
        this.hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
        this.hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        this.hikariConfig.setPoolName(plugin.getName() + "Pool");
        this.setupConfig();

        this.dataSource = new HikariDataSource(this.hikariConfig);
    }

    public void load() {
        this.dbExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(1);

            @Override
            public Thread newThread(final Runnable runnable) {
                final Thread thread = new Thread(runnable, "SunLight-DB-" + this.counter.getAndIncrement());
                thread.setDaemon(true);
                return thread;
            }
        });

        if (this.config.getSyncInterval() > 0 && this.databaseType != DatabaseType.SQLITE) {
            this.syncTask = this.plugin.scheduler().runTaskTimerAsync(this.synchronizer::syncAll, 0L,
                    this.config.getSyncInterval());
            this.plugin
                    .info("Enabled data synchronization with " + this.config.getSyncInterval() + " seconds interval.");
        }
        if (this.config.isPurgeEnabled() && this.config.getPurgePeriod() > 0) {
            // this.purge();
        }
    }

    public void shutdown() {
        if (this.syncTask != null) {
            this.syncTask.cancel();
            this.syncTask = null;
        }

        final ExecutorService executor = this.dbExecutor;
        this.dbExecutor = null;
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                    final List<Runnable> dropped = executor.shutdownNow();
                    this.plugin.warn(
                            "[DB] Executor did not terminate in time, dropped " + dropped.size() + " queued task(s).");
                }
            } catch (final InterruptedException exception) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        if (this.dataSource != null && !this.dataSource.isClosed()) {
            this.dataSource.close();
        }
    }

    private String getJdbcUrl() {
        if (this.databaseType == DatabaseType.SQLITE) {
            final String filePath = this.plugin.getDataFolder().getAbsolutePath() + "/" + this.config.getFilename();
            return "jdbc:sqlite:" + filePath;
        }

        final String host = this.config.getHost();
        final String database = this.config.getDatabase();
        final String options = this.config.getUrlOptions();
        return "jdbc:mysql://" + host + "/" + database + options;
    }

    protected void setupConfig() {
        if (this.databaseType == DatabaseType.SQLITE) {
            this.hikariConfig.setMaximumPoolSize(1);
        } else {
            this.hikariConfig.setUsername(this.config.getUsername());
            this.hikariConfig.setPassword(this.config.getPassword());
            this.hikariConfig.setMaxLifetime(this.config.getMaxLifetime());
            this.hikariConfig.setConnectionInitSql(
                    "SET %s= '%s';".formatted(DatabaseConstants.SQL_VAR_SERVER_INSTANCE, this.config.getServerId()));
        }
    }

    public SunLightPlugin plugin() {
        return this.plugin;
    }

    public DatabaseConfig config() {
        return this.config;
    }

    public HikariConfig hikariConfig() {
        return this.hikariConfig;
    }

    public DatabaseType databaseType() {
        return this.databaseType;
    }

    public String tablePrefix() {
        return this.config.getTablePrefix();
    }

    public final Connection getConnection() throws SQLException {
        return this.dataSource.getConnection();
    }

    private ExecutorService executor() {
        final ExecutorService executor = this.dbExecutor;
        return executor == null || executor.isShutdown() ? null : executor;
    }

    public CompletableFuture<Void> runDb(final ThrowingRunnable runnable) {
        final ExecutorService executor = this.executor();
        if (executor == null) {
            try {
                runnable.run();
                return CompletableFuture.completedFuture(null);
            } catch (final Throwable throwable) {
                return CompletableFuture.failedFuture(throwable);
            }
        }

        return CompletableFuture.runAsync(() -> {
            try {
                runnable.run();
            } catch (final Throwable throwable) {
                this.plugin.error("[DB] Async task failed: " + throwable.getMessage());
                throwable.printStackTrace();
                throw throwable instanceof final RuntimeException runtime ? runtime : new RuntimeException(throwable);
            }
        }, executor);
    }

    public <T> CompletableFuture<T> supplyDb(final ThrowingSupplier<T> supplier) {
        final ExecutorService executor = this.executor();
        if (executor == null) {
            try {
                return CompletableFuture.completedFuture(supplier.get());
            } catch (final Throwable throwable) {
                return CompletableFuture.failedFuture(throwable);
            }
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                return supplier.get();
            } catch (final Throwable throwable) {
                this.plugin.error("[DB] Async task failed: " + throwable.getMessage());
                throwable.printStackTrace();
                throw throwable instanceof final RuntimeException runtime ? runtime : new RuntimeException(throwable);
            }
        }, executor);
    }

    public CompletableFuture<Void> runDb(final ConnectionConsumer consumer) {
        return this.runDb(() -> {
            try (Connection connection = this.getConnection()) {
                consumer.accept(connection);
            }
        });
    }

    public <T> CompletableFuture<T> supplyDb(final ConnectionFunction<T> supplier) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection()) {
                return supplier.apply(connection);
            }
        });
    }

    public CompletableFuture<Void> runDbStatement(final StatementConsumer consumer) {
        return this.runDb(() -> {
            try (Connection connection = this.getConnection(); Statement statement = connection.createStatement()) {
                consumer.accept(connection, statement);
            }
        });
    }

    public <T> CompletableFuture<T> supplyDbStatement(final StatementFunction<T> supplier) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection(); Statement statement = connection.createStatement()) {
                return supplier.apply(connection, statement);
            }
        });
    }

    public CompletableFuture<Void> runDbStatement(final String sql, final PreparedStatementConsumer consumer) {
        return this.runDb(() -> {
            try (Connection connection = this.getConnection();
                    PreparedStatement statement = connection.prepareStatement(sql)) {
                consumer.accept(connection, statement);
            }
        });
    }

    public <T> CompletableFuture<T> supplyDbStatement(final String sql, final PreparedStatementFunction<T> supplier) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection();
                    PreparedStatement statement = connection.prepareStatement(sql)) {
                return supplier.apply(connection, statement);
            }
        });
    }

    public <T> CompletableFuture<T> inTransaction(final ConnectionFunction<T> work) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection()) {
                final boolean old = connection.getAutoCommit();
                connection.setAutoCommit(false);
                try {
                    final T result = work.apply(connection);
                    connection.commit();
                    return result;
                } catch (final Exception exception) {
                    try {
                        connection.rollback();
                    } catch (final SQLException ignored) {
                    }
                    if (exception instanceof final RuntimeException runtime) {
                        throw runtime;
                    }
                    throw new RuntimeException(exception);
                } finally {
                    try {
                        connection.setAutoCommit(old);
                    } catch (final SQLException ignored) {
                    }
                }
            } catch (final SQLException exception) {
                throw new RuntimeException(exception);
            }
        });
    }

    public CompletableFuture<Void> inTransaction(final ConnectionConsumer work) {
        return this.inTransaction(connection -> {
            work.accept(connection);
            return null;
        });
    }

    public boolean allTables(final Connection connection) throws SQLException {
        try (ResultSet tables = connection.getMetaData().getTables(null, null, this.tablePrefix(), null)) {
            return tables.next();
        }
    }

    public boolean hasTable(final Connection connection, final String table) throws SQLException {
        try (ResultSet tables = connection.getMetaData().getTables(null, null, table, null)) {
            return tables.next();
        }
    }

    public CompletableFuture<Boolean> hasColumn(final Table table, final Column<?> column) {
        return this.hasColumn(table.getName(), column.getName());
    }

    public CompletableFuture<Boolean> hasColumn(final String table, final Column<?> column) {
        return this.hasColumn(table, column.getName());
    }

    public CompletableFuture<Boolean> hasColumn(final String table, final String columnName) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection()) {
                return this.hasColumn(connection, table, columnName);
            } catch (final SQLException exception) {
                throw new RuntimeException(exception);
            }
        });
    }

    public boolean hasColumn(final Connection connection, final String table, final String columnName)
            throws SQLException {
        final String quotedTable = "`" + table.replace("`", "``") + "`";
        try (Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery("SELECT * FROM " + quotedTable + " LIMIT 0")) {
            final ResultSetMetaData metaData = resultSet.getMetaData();
            final int columns = metaData.getColumnCount();
            for (int index = 1; index <= columns; index++) {
                if (columnName.equalsIgnoreCase(metaData.getColumnName(index))) {
                    return true;
                }
            }
            return false;
        }
    }

    public CompletableFuture<Boolean> hasIndex(final String tableName, final String indexName) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection()) {
                return this.hasIndex(connection, tableName, indexName);
            } catch (final SQLException exception) {
                throw new RuntimeException(exception);
            }
        });
    }

    public boolean hasIndex(final Connection connection, final String tableName, final String indexName)
            throws SQLException {
        if (this.databaseType == DatabaseType.SQLITE) {
            final String query = "SELECT 1 FROM sqlite_master WHERE type = 'index' AND name = ?";
            try (PreparedStatement statement = connection.prepareStatement(query)) {
                statement.setString(1, indexName);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next();
                }
            }
        }

        final String query = "SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS "
                + "WHERE table_schema = DATABASE() AND table_name = ? AND index_name = ?";
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setString(1, tableName);
            statement.setString(2, indexName);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    public <R> CompletableFuture<List<R>> select(final Table table, final QueryStatement<R> query,
            final Wheres<?> where) {
        return this.select(table.getName(), query, where, null);
    }

    public <R> CompletableFuture<List<R>> select(final Table table, final QueryStatement<R> query,
            final Wheres<?> where, final Integer limit) {
        return this.select(table.getName(), query, where, limit);
    }

    public <R> CompletableFuture<List<R>> select(final String table, final QueryStatement<R> query,
            final Wheres<?> where, final Integer limit) {
        return this.supplyDb(() -> {
            final ArrayList<R> results = new ArrayList<>();
            final Object entity = new Object(); // dummy object to get WHERE values.

            try (Connection connection = this.getConnection();
                    PreparedStatement statement = connection.prepareStatement(query.toSql(table, where, limit))) {
                if (where != null) {
                    @SuppressWarnings("unchecked")
                    final List<PropertyAccessor<Object, Object>> params = (List<PropertyAccessor<Object, Object>>) (List<?>) where
                            .getParameters();
                    for (int index = 0; index < params.size(); index++) {
                        statement.setObject(index + 1, params.get(index).access(entity));
                    }
                }

                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        final R result = query.map(resultSet);
                        if (result == null) {
                            continue;
                        }
                        results.add(result);
                    }
                }
            } catch (final SQLException exception) {
                this.plugin.error("[DB] Select failed for table '" + table + "': " + exception.getMessage());
                exception.printStackTrace();
            }

            return results;
        });
    }

    public <R> CompletableFuture<List<R>> selectWhere(final Table table, final QueryStatement<R> query,
            final Wheres<?> where) {
        return this.select(table, query, where, null);
    }

    public <R> CompletableFuture<List<R>> selectAny(final Table table, final QueryStatement<R> query) {
        return this.select(table.getName(), query, null, null);
    }

    public <R> CompletableFuture<List<R>> selectAny(final String table, final QueryStatement<R> query) {
        return this.select(table, query, null, null);
    }

    public <R> CompletableFuture<Optional<R>> selectFirst(final Table table, final QueryStatement<R> query) {
        return this.selectFirst(table.getName(), query, null);
    }

    public <R> CompletableFuture<Optional<R>> selectFirst(final String table, final QueryStatement<R> query) {
        return this.selectFirst(table, query, null);
    }

    public <R> CompletableFuture<Optional<R>> selectFirst(final Table table, final QueryStatement<R> query,
            final Wheres<?> where) {
        return this.selectFirst(table.getName(), query, where);
    }

    @SuppressWarnings("unchecked")
    public <R> CompletableFuture<Optional<R>> selectFirst(final String table, final QueryStatement<R> query,
            final Wheres<?> where) {
        return this.supplyDbStatement(query.toSql(table, where, null), (c, statement) -> {
            final Object entity = new Object(); // dummy object to get WHERE values.

            if (where != null) {
                final List<PropertyAccessor<Object, Object>> params = (List<PropertyAccessor<Object, Object>>) (List<?>) where
                        .getParameters();
                for (int index = 0; index < params.size(); index++) {
                    statement.setObject(index + 1, params.get(index).access(entity));
                }
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    final R result = query.map(resultSet);
                    if (result != null) {
                        return Optional.ofNullable(result);
                    }
                }
            }

            return Optional.empty();
        });
    }

    public <T> CompletableFuture<Void> insert(final Table table, final InsertStatement<T> statement, final T entity) {
        return this.executeBatch(table, statement, entity, null);
    }

    public <T> CompletableFuture<Void> insert(final Table table, final InsertStatement<T> statement,
            final Collection<T> entities) {
        return this.executeBatch(table, statement, entities, null);
    }

    public <T> CompletableFuture<Void> update(final Table table, final UpdateStatement<T> statement, final T entity) {
        return this.update(table, statement, entity, null);
    }

    public <T> CompletableFuture<Void> update(final Table table, final UpdateStatement<T> statement,
            final Collection<T> entities) {
        return this.update(table, statement, entities, null);
    }

    public <T> CompletableFuture<Void> update(final Table table, final UpdateStatement<T> statement, final T entity,
            final Wheres<T> wheres) {
        return this.executeBatch(table, statement, entity, wheres);
    }

    public <T> CompletableFuture<Void> update(final Table table, final UpdateStatement<T> statement,
            final Collection<T> entities, final Wheres<T> wheres) {
        return this.executeBatch(table, statement, entities, wheres);
    }

    public CompletableFuture<Void> delete(final Table table) {
        return this.delete(table, (Wheres<Object>) null);
    }

    @SuppressWarnings("unchecked")
    public CompletableFuture<Void> delete(final Table table, final Wheres<?> wheres) {
        return this.executeBatch(table.getName(), new DeleteStatement<>(), new Object(), (Wheres<Object>) wheres);
    }

    public <T> CompletableFuture<Void> delete(final Table table, final T entity) {
        return this.delete(table, entity, null);
    }

    public <T> CompletableFuture<Void> delete(final Table table, final T entity, final Wheres<T> wheres) {
        return this.executeBatch(table, new DeleteStatement<>(), entity, wheres);
    }

    public <T> CompletableFuture<Void> delete(final Table table, final Collection<T> entities) {
        return this.delete(table, entities, (Wheres<T>) null);
    }

    public <T> CompletableFuture<Void> delete(final Table table, final Collection<T> entities, final Wheres<T> wheres) {
        return this.executeBatch(table, new DeleteStatement<>(), entities, wheres);
    }

    public <T> CompletableFuture<Void> executeBatch(final Table table, final BatchStatement<T> query, final T entity,
            final Wheres<T> wheres) {
        return this.executeBatch(table.getName(), query, entity, wheres);
    }

    public <T> CompletableFuture<Void> executeBatch(final String table, final BatchStatement<T> query, final T entity,
            final Wheres<T> where) {
        if (entity == null) {
            return CompletableFuture.completedFuture(null);
        }

        return this.runDb(() -> {
            try (Connection connection = this.getConnection();
                    PreparedStatement statement = connection
                            .prepareStatement(query.toSql(this.databaseType, table, where))) {
                query.prepare(statement, entity, where);
                statement.addBatch();
                statement.executeBatch();
            } catch (final SQLException exception) {
                this.plugin.error("[DB] Batch execution failed for table '" + table + "': " + exception.getMessage());
                exception.printStackTrace();
            }
        });
    }

    public <T> CompletableFuture<Void> executeBatch(final Table table, final BatchStatement<T> query,
            final Collection<T> entities, final Wheres<T> wheres) {
        return this.executeBatch(table.getName(), query, entities, wheres);
    }

    public <T> CompletableFuture<Void> executeBatch(final String table, final BatchStatement<T> query,
            final Collection<T> entities, final Wheres<T> where) {
        if (entities == null || entities.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        return this.runDb(() -> {
            try (Connection connection = this.getConnection();
                    PreparedStatement statement = connection
                            .prepareStatement(query.toSql(this.databaseType, table, where))) {
                int entityCount = 0;
                final int batchSize = 500;

                for (final T entity : entities) {
                    query.prepare(statement, entity, where);
                    statement.addBatch();
                    entityCount++;

                    if (entityCount % batchSize == 0 || entityCount == entities.size()) {
                        statement.executeBatch();
                    }
                }
            } catch (final SQLException exception) {
                this.plugin.error("[DB] Batch execution failed for table '" + table + "': " + exception.getMessage());
                exception.printStackTrace();
            }
        });
    }

    public CompletableFuture<Integer> executeUpdate(final String sql) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection();
                    PreparedStatement statement = connection.prepareStatement(sql)) {
                return statement.executeUpdate();
            } catch (final SQLException exception) {
                throw new RuntimeException(exception);
            }
        });
    }

    public int executeUpdate(final Connection connection, final String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            return statement.executeUpdate();
        }
    }

    public CompletableFuture<Integer> executeUpdate(final String sql, final PreparedStatementConsumer binder) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection();
                    PreparedStatement statement = connection.prepareStatement(sql)) {
                binder.accept(connection, statement);
                return statement.executeUpdate();
            } catch (final SQLException exception) {
                throw new RuntimeException(exception);
            }
        });
    }

    public <T> CompletableFuture<List<T>> queryList(final String sql, final PreparedStatementConsumer binder,
            final Function<ResultSet, T> mapper) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection();
                    PreparedStatement statement = connection.prepareStatement(sql)) {
                if (binder != null) {
                    binder.accept(connection, statement);
                }
                try (ResultSet resultSet = statement.executeQuery()) {
                    final List<T> out = new ArrayList<>();
                    while (resultSet.next()) {
                        final T value = mapper.apply(resultSet);
                        if (value != null) {
                            out.add(value);
                        }
                    }
                    return out;
                }
            } catch (final SQLException exception) {
                throw new RuntimeException(exception);
            }
        });
    }

    public <T> CompletableFuture<Optional<T>> queryOne(final String sql, final PreparedStatementConsumer binder,
            final Function<ResultSet, T> mapper) {
        return this.supplyDb(() -> {
            try (Connection connection = this.getConnection();
                    PreparedStatement statement = connection.prepareStatement(sql)) {
                if (binder != null) {
                    binder.accept(connection, statement);
                }
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (!resultSet.next()) {
                        return Optional.<T>empty();
                    }
                    return Optional.ofNullable(mapper.apply(resultSet));
                }
            } catch (final SQLException exception) {
                throw new RuntimeException(exception);
            }
        });
    }

    public void addTableSync(final Table table, final Consumer<ResultSet> consumer) {
        this.addTableSync(table.getName(), consumer);
    }

    public void addTableSync(final String tableName, final Consumer<ResultSet> consumer) {
        if (this.config.getSyncInterval() > 0 && this.databaseType == DatabaseType.MYSQL) {
            this.synchronizer.addTable(tableName, consumer);
        }
    }

    public CompletableFuture<Void> createTable(final Table table) {
        return this.runDb(() -> {
            try (Connection connection = this.getConnection();
                    Statement statement = connection.createStatement()) {
                statement.executeUpdate(table.toSqlCreate(this.databaseType));

                for (final Column<?> column : table.getColumns()) {
                    if (this.hasColumn(connection, table.getName(), column.getName())) {
                        continue;
                    }
                    final String addColumnSql = "ALTER TABLE " + table.getName() + " ADD COLUMN "
                            + column.toSqlWithDefault(this.databaseType);
                    statement.executeUpdate(addColumnSql);
                }
            } catch (final SQLException exception) {
                this.plugin.error(
                        "[DB] Failed to create/update table '" + table.getName() + "': " + exception.getMessage());
                exception.printStackTrace();
            }
        });
    }

    public CompletableFuture<Void> renameColumn(final Table table, final Column<?> column, final String targetName) {
        return this.renameColumn(table, column.getQuotedName(), targetName);
    }

    public CompletableFuture<Void> renameColumn(final Table table, final String sourceName, final String targetName) {
        return this.runDb(() -> {
            try (Connection connection = this.getConnection()) {
                if (!this.hasColumn(connection, table.getName(), sourceName)) {
                    return;
                }

                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate(table.toSqlRenameColumn(this.databaseType, sourceName, targetName));
                }
            } catch (final SQLException exception) {
                this.plugin.error("[DB] Failed to rename column '" + sourceName + "' to '" + targetName + "' in table '"
                        + table.getName() + "': " + exception.getMessage());
                exception.printStackTrace();
            }
        });
    }

    public CompletableFuture<Void> dropColumn(final Table table, final String... columnNames) {
        return this.runDb(() -> {
            try (Connection connection = this.getConnection()) {
                for (final String columnName : columnNames) {
                    if (!this.hasColumn(connection, table.getName(), columnName)) {
                        continue;
                    }

                    try (Statement statement = connection.createStatement()) {
                        statement.executeUpdate(table.toSqlDropColumn(this.databaseType, columnName));
                    } catch (final SQLException exception) {
                        this.plugin.error("[DB] Failed to drop column '" + columnName + "' from table '"
                                + table.getName() + "': " + exception.getMessage());
                    }
                }
            } catch (final SQLException exception) {
                this.plugin.error(
                        "[DB] Failed to drop columns from table '" + table.getName() + "': " + exception.getMessage());
                exception.printStackTrace();
            }
        });
    }

    public CompletableFuture<Boolean> contains(final Table table, final Wheres<?> wheres) {
        return this.selectFirst(table.getName(), ROW_LOOKUP, wheres).thenApply(Optional::isPresent);
    }
}

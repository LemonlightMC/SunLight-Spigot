package su.nightexpress.sunlight.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import su.nightexpress.nightcore.db.AbstractDatabaseManager;
import su.nightexpress.nightcore.db.column.Column;
import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.statement.template.InsertStatement;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.nightcore.db.statement.template.UpdateStatement;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.nightcore.user.UserInfo;
import su.nightexpress.nightcore.user.data.UserDataSchema;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.command.CommandKey;
import su.nightexpress.sunlight.data.serialize.CommandKeySerializer;
import su.nightexpress.sunlight.data.serialize.EnumSetSerializer;
import su.nightexpress.sunlight.data.serialize.InstantSerializer;
import su.nightexpress.sunlight.data.serialize.UserInfoSerializer;
import su.nightexpress.sunlight.user.SunUser;
import su.nightexpress.sunlight.user.UserDataCleanup;

import java.net.InetAddress;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public class DataHandler extends AbstractDatabaseManager<SunLightPlugin> implements UserDataSchema<SunUser> {

    private static final int CLEANUP_BATCH_SIZE = 500;

    public static final Gson GSON = new GsonBuilder()
            .enableComplexMapKeySerialization() // To trigger adapters for custom Map keys (used by commandCooldowns).
            .registerTypeAdapter(UserInfo.class, new UserInfoSerializer())
            .registerTypeAdapter(CommandKey.class, new CommandKeySerializer())
            .registerTypeAdapter(Instant.class, new InstantSerializer())
            .registerTypeHierarchyAdapter(java.util.EnumSet.class, new EnumSetSerializer())
            .create();

    private final Table usersTable;
    private volatile ExecutorService dbExecutor;

    public DataHandler(SunLightPlugin plugin) {
        super(plugin);

        this.usersTable = Table.builder(this.getTablePrefix() + "_users")
                .withColumn(UserColumns.ID)
                .withColumn(UserColumns.UUID)
                .withColumn(UserColumns.NAME)
                .withColumn(UserColumns.DATE_CREATED)
                .withColumn(UserColumns.LAST_ONLINE)
                .withColumn(UserColumns.INET_ADDRESS)
                .withColumn(UserColumns.COMMAND_COOLDOWNS)
                .withColumn(UserColumns.PROPERTIES)
                .build();
    }

    @Override
    public void onSynchronize() {
        this.synchronizer.syncAll();
    }

    @Override
    protected void onInitialize() {
        this.dbExecutor = this.createExecutor();
        this.createTable(this.usersTable);

        this.dropColumn(this.usersTable, "ignoredUsers", "cooldowns", "settings");
    }

    @Override
    protected void onClose() {
        this.shutdownExecutor();
    }

    @Override
    public void onPurge() {

    }

    private ExecutorService createExecutor() {
        ThreadFactory factory = new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(1);

            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "SunLight-DB-" + this.counter.getAndIncrement());
                thread.setDaemon(true);
                return thread;
            }
        };
        return Executors.newSingleThreadExecutor(factory);
    }

    private void shutdownExecutor() {
        ExecutorService executor = this.dbExecutor;
        this.dbExecutor = null;
        if (executor == null) return;

        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                List<Runnable> dropped = executor.shutdownNow();
                this.plugin.warn("[DB] Executor did not terminate in time, dropped " + dropped.size() + " queued task(s).");
            }
        }
        catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private ExecutorService executor() {
        ExecutorService executor = this.dbExecutor;
        return executor == null || executor.isShutdown() ? null : executor;
    }

    public CompletableFuture<Void> runDb(Runnable runnable) {
        ExecutorService executor = this.executor();
        if (executor == null) {
            try {
                runnable.run();
                return CompletableFuture.completedFuture(null);
            }
            catch (Throwable throwable) {
                return CompletableFuture.failedFuture(throwable);
            }
        }

        return CompletableFuture.runAsync(() -> {
            try {
                runnable.run();
            }
            catch (Throwable throwable) {
                this.plugin.error("[DB] Async task failed: " + throwable.getMessage());
                throwable.printStackTrace();
                throw throwable instanceof RuntimeException runtime ? runtime : new RuntimeException(throwable);
            }
        }, executor);
    }

    public <T> CompletableFuture<T> supplyDb(Supplier<T> supplier) {
        ExecutorService executor = this.executor();
        if (executor == null) {
            try {
                return CompletableFuture.completedFuture(supplier.get());
            }
            catch (Throwable throwable) {
                return CompletableFuture.failedFuture(throwable);
            }
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                return supplier.get();
            }
            catch (Throwable throwable) {
                this.plugin.error("[DB] Async task failed: " + throwable.getMessage());
                throwable.printStackTrace();
                throw throwable instanceof RuntimeException runtime ? runtime : new RuntimeException(throwable);
            }
        }, executor);
    }

    @Override
    public Table getUsersTable() {
        return this.usersTable;
    }

    @Override
    public Column<UUID> getUserIdColumn() {
        return UserColumns.UUID;
    }

    @Override
    public Column<String> getUserNameColumn() {
        return UserColumns.NAME;
    }

    @Override
    public SelectStatement<SunUser> getUserSelectStatement() {
        return DataQueries.SELECT_USER;
    }

    @Override
    public UpdateStatement<SunUser> getUserUpdateStatement() {
        return DataQueries.UPDATE_USER;
    }

    @Override
    public UpdateStatement<SunUser> getUserTinyUpdateStatement() {
        return DataQueries.UPDATE_USER_TINY;
    }

    @Override
    public InsertStatement<SunUser> getUserInsertStatement() {
        return DataQueries.INSERT_USER;
    }

    public Optional<UserInfo> loadProfile(String playerName) {
        return this.selectFirst(this.usersTable, DataQueries.SELECT_PROFILE,
                Wheres.where(UserColumns.NAME, Operator.EQUALS_IGNORE_CASE, o -> playerName));
    }

    public Optional<InetAddress> loadInetAddress(UUID playerId) {
        return this.selectFirst(this.usersTable, DataQueries.SELECT_INET,
                Wheres.whereUUID(UserColumns.UUID, o -> playerId));
    }

    public List<UserInfo> getProfilesByInet(InetAddress address) {
        String host = address.getHostAddress();

        return this.selectWhere(this.usersTable, DataQueries.SELECT_PROFILE,
                Wheres.where(UserColumns.INET_ADDRESS, Operator.EQUALS, o -> host));
    }

    private static final SelectStatement<UserDataCleanup.PropertiesRow> SELECT_PROPERTIES_RAW = SelectStatement
            .builder(DataHandler::mapPropertiesRow)
            .column(UserColumns.UUID, UserColumns.PROPERTIES)
            .build();

    private static final UpdateStatement<UserDataCleanup.PropertiesRow> UPDATE_PROPERTIES = UpdateStatement
            .builder(UserDataCleanup.PropertiesRow.class)
            .setString(UserColumns.PROPERTIES, UserDataCleanup.PropertiesRow::propertiesJson)
            .build();

    private static UserDataCleanup.PropertiesRow mapPropertiesRow(ResultSet resultSet) {
        try {
            String uuidRaw = resultSet.getString("uuid");
            if (uuidRaw == null || uuidRaw.isBlank()) return null;

            UUID uuid = UUID.fromString(uuidRaw);
            String properties = resultSet.getString("properties");
            if (properties == null) properties = "{}";

            return new UserDataCleanup.PropertiesRow(uuid, properties);
        }
        catch (Exception exception) {
            return null;
        }
    }

    public UserDataCleanup.Result cleanupUserProperties(boolean includeSafe, boolean dryRun) {
        List<UserDataCleanup.PropertiesRow> rows = this.selectAny(this.usersTable, SELECT_PROPERTIES_RAW);

        int rowsScanned = 0;
        int rowsChanged = 0;
        int unregisteredRemoved = 0;
        int safeRemoved = 0;
        int parseErrors = 0;
        Set<String> safeSet = includeSafe ? UserDataCleanup.SAFE_REMOVABLE_PROPERTIES : Set.of();
        List<UserDataCleanup.PropertiesRow> changed = new ArrayList<>();

        for (UserDataCleanup.PropertiesRow row : rows) {
            if (row == null) continue;
            rowsScanned++;

            String jsonString = row.propertiesJson();
            if (jsonString == null || jsonString.isBlank()) continue;

            JsonObject json;
            try {
                JsonElement root = JsonParser.parseString(jsonString);
                if (root == null || !root.isJsonObject()) {
                    parseErrors++;
                    continue;
                }
                json = root.getAsJsonObject();
            }
            catch (Exception exception) {
                parseErrors++;
                continue;
            }

            if (json.isEmpty()) continue;

            List<String> toRemove = new ArrayList<>();
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                String key = entry.getKey();
                if (key == null) continue;

                if (!UserDataCleanup.isRegistered(key)) {
                    toRemove.add(key);
                    unregisteredRemoved++;
                }
                else if (includeSafe && safeSet.contains(UserDataCleanup.normalizeKey(key))) {
                    toRemove.add(key);
                    safeRemoved++;
                }
            }

            if (toRemove.isEmpty()) continue;

            toRemove.forEach(json::remove);
            rowsChanged++;
            if (!dryRun) {
                changed.add(new UserDataCleanup.PropertiesRow(row.uuid(), GSON.toJson(json)));
            }
        }

        if (!dryRun && !changed.isEmpty()) {
            Wheres<UserDataCleanup.PropertiesRow> wheres = Wheres.whereUUID(UserColumns.UUID,
                    UserDataCleanup.PropertiesRow::uuid);
            for (int index = 0; index < changed.size(); index += CLEANUP_BATCH_SIZE) {
                int end = Math.min(index + CLEANUP_BATCH_SIZE, changed.size());
                this.executeBatch(this.usersTable, UPDATE_PROPERTIES, changed.subList(index, end), wheres);
            }
        }

        return new UserDataCleanup.Result(rowsScanned, rowsChanged, unregisteredRemoved, safeRemoved, parseErrors,
                dryRun, includeSafe);
    }
}

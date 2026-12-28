package su.nightexpress.sunlight.user;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.entity.Player;
import su.nightexpress.nightcore.bridge.scheduler.AdaptedTask;
import su.nightexpress.nightcore.db.column.Column;
import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.statement.template.InsertStatement;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.nightcore.db.statement.template.UpdateStatement;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.nightcore.user.UserInfo;
import su.nightexpress.nightcore.user.UserTemplate;
import su.nightexpress.nightcore.user.cache.UserRepository;
import su.nightexpress.nightcore.userdata.UserDataSettings;
import su.nightexpress.nightcore.util.Players;
import su.nightexpress.sunlight.SLUtils;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.command.CommandKey;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.data.DataQueries;
import su.nightexpress.sunlight.data.UserColumns;
import su.nightexpress.sunlight.utils.Utils;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class UserManager {

    private static final int CLEANUP_BATCH_SIZE = 500;
    private static final long CACHE_LIFETIME_TICKS = 20L * 60L * 5L; // 5 minutes

    private final SunLightPlugin plugin;
    private final DataHandler dataHandler;
    private final UserRepository<SunUser> repository;
    private final UserDataSettings settings;

    private final Table usersTable;

    private UserListener userListener;
    private AdaptedTask saveTask;
    private AdaptedTask cleanTask;

    private static final SelectStatement<UserDataCleanup.PropertiesRow> SELECT_PROPERTIES_RAW = SelectStatement
            .builder(UserManager::mapPropertiesRow)
            .column(UserColumns.UUID, UserColumns.PROPERTIES)
            .build();

    private static final UpdateStatement<UserDataCleanup.PropertiesRow> UPDATE_PROPERTIES = UpdateStatement
            .builder(UserDataCleanup.PropertiesRow.class)
            .setString(UserColumns.PROPERTIES, UserDataCleanup.PropertiesRow::propertiesJson)
            .build();

    public UserManager(final SunLightPlugin plugin, final DataHandler dataHandler) {
        this.plugin = plugin;
        this.dataHandler = dataHandler;
        this.repository = new UserRepository<>();
        this.settings = new UserDataSettings();

        this.usersTable = Table.builder(dataHandler.tablePrefix() + "_users")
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

    public void load() {
        this.settings.load(this.plugin.getEngineConfig());

        this.saveTask = this.plugin.scheduler().runTaskTimerAsync(this::saveDirty, 0L, this.settings.getSaveInterval());
        this.cleanTask = this.plugin.scheduler().runTaskTimerAsync(this.repository::cleanExpired, CACHE_LIFETIME_TICKS,
                CACHE_LIFETIME_TICKS);

        this.loadProfiles().thenAccept(profiles -> profiles
                .forEach(userInfo -> this.repository.addNameIdMapping(userInfo.name(), userInfo.id())));

        this.plugin.onPostLoad(() -> {
            this.loadOnline();
            synchronizeUserData();
        });

        this.userListener = new UserListener(this.plugin, this);
        this.userListener.registerListeners();
    }

    public void shutdown() {
        this.saveDirty();

        if (this.userListener != null) {
            this.userListener.unregisterListeners();
            this.userListener = null;
        }
        if (this.saveTask != null) {
            this.saveTask.cancel();
            this.saveTask = null;
        }
        if (this.cleanTask != null) {
            this.cleanTask.cancel();
            this.cleanTask = null;
        }

        this.repository.clear();
    }

    public UserRepository<SunUser> getRepository() {
        return this.repository;
    }

    public Optional<SunUser> getCached(final UUID uuid) {
        return this.repository.getById(uuid);
    }

    public Optional<SunUser> getCached(final String name) {
        return this.repository.getByName(name);
    }

    public SunUser getCachedOrCreate(final Player player) {
        return this.repository.getById(player.getUniqueId()).orElseGet(
                () -> this.create(player.getUniqueId(), player.getName(), SLUtils.getInetAddress(player).orElse(null)));
    }

    public Table getUsersTable() {
        return this.usersTable;
    }

    public Column<UUID> getUserIdColumn() {
        return UserColumns.UUID;
    }

    public Column<String> getUserNameColumn() {
        return UserColumns.NAME;
    }

    public SelectStatement<SunUser> getUserSelectStatement() {
        return DataQueries.SELECT_USER;
    }

    public UpdateStatement<SunUser> getUserUpdateStatement() {
        return DataQueries.UPDATE_USER;
    }

    public UpdateStatement<SunUser> getUserTinyUpdateStatement() {
        return DataQueries.UPDATE_USER_TINY;
    }

    public InsertStatement<SunUser> getUserInsertStatement() {
        return DataQueries.INSERT_USER;
    }

    public CompletableFuture<Optional<UserInfo>> loadProfile(final String playerName) {
        return this.dataHandler.selectFirst(this.usersTable, DataQueries.SELECT_PROFILE,
                Wheres.where(UserColumns.NAME, Operator.EQUALS_IGNORE_CASE, o -> playerName));
    }

    public CompletableFuture<Optional<InetAddress>> loadInetAddress(final UUID playerId) {
        final Player target = Utils.getPlayer(playerId);
        if (target != null) {
            return CompletableFuture.completedFuture(SLUtils.getInetAddress(target));
        }

        final Optional<SunUser> cached = this.repository.getById(playerId);
        if (cached.isPresent()) {
            return CompletableFuture.completedFuture(cached.get().getLatestAddress());
        }

        return this.dataHandler.selectFirst(this.usersTable, DataQueries.SELECT_INET,
                Wheres.whereUUID(UserColumns.UUID, o -> playerId));
    }

    public CompletableFuture<List<UserInfo>> getProfilesByInet(final InetAddress address) {
        final String host = address.getHostAddress();
        return this.dataHandler.select(this.usersTable, DataQueries.SELECT_PROFILE,
                Wheres.where(UserColumns.INET_ADDRESS, Operator.EQUALS, o -> host));
    }

    private static UserDataCleanup.PropertiesRow mapPropertiesRow(final ResultSet resultSet) {
        try {
            final String uuidRaw = resultSet.getString("uuid");
            if (uuidRaw == null || uuidRaw.isBlank()) {
                return null;
            }

            final UUID uuid = UUID.fromString(uuidRaw);
            String properties = resultSet.getString("properties");
            if (properties == null) {
                properties = "{}";
            }

            return new UserDataCleanup.PropertiesRow(uuid, properties);
        } catch (final Exception exception) {
            return null;
        }
    }

    public CompletableFuture<UserDataCleanup.Result> cleanupUserProperties(final boolean includeSafe,
            final boolean dryRun) {
        return this.dataHandler.selectAny(this.usersTable, SELECT_PROPERTIES_RAW).thenCompose(rows -> {
            int rowsScanned = 0;
            int rowsChanged = 0;
            int unregisteredRemoved = 0;
            int safeRemoved = 0;
            int parseErrors = 0;
            final Set<String> safeSet = includeSafe ? UserDataCleanup.SAFE_REMOVABLE_PROPERTIES : Set.of();
            final List<UserDataCleanup.PropertiesRow> changed = new ArrayList<>();

            for (final UserDataCleanup.PropertiesRow row : rows) {
                if (row == null) {
                    continue;
                }
                rowsScanned++;

                final String jsonString = row.propertiesJson();
                if (jsonString.isBlank()) {
                    continue;
                }

                final JsonObject json;
                try {
                    final JsonElement root = JsonParser.parseString(jsonString);
                    if (root == null || !root.isJsonObject()) {
                        parseErrors++;
                        continue;
                    }
                    json = root.getAsJsonObject();
                } catch (final Exception exception) {
                    parseErrors++;
                    continue;
                }

                if (json.isEmpty()) {
                    continue;
                }

                final List<String> toRemove = new ArrayList<>();
                for (final Map.Entry<String, JsonElement> entry : json.entrySet()) {
                    final String key = entry.getKey();
                    if (key == null) {
                        continue;
                    }

                    if (!UserDataCleanup.isRegistered(key)) {
                        toRemove.add(key);
                        unregisteredRemoved++;
                    } else if (includeSafe && safeSet.contains(UserDataCleanup.normalizeKey(key))) {
                        toRemove.add(key);
                        safeRemoved++;
                    }
                }

                if (toRemove.isEmpty()) {
                    continue;
                }

                toRemove.forEach(json::remove);
                rowsChanged++;
                if (!dryRun) {
                    changed.add(new UserDataCleanup.PropertiesRow(row.uuid(), DataHandler.GSON.toJson(json)));
                }
            }

            final UserDataCleanup.Result result = new UserDataCleanup.Result(rowsScanned, rowsChanged,
                    unregisteredRemoved, safeRemoved, parseErrors, dryRun, includeSafe);
            if (dryRun || changed.isEmpty()) {
                return CompletableFuture.completedFuture(result);
            }

            final Wheres<UserDataCleanup.PropertiesRow> wheres = Wheres.whereUUID(UserColumns.UUID,
                    UserDataCleanup.PropertiesRow::uuid);
            CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
            for (int index = 0; index < changed.size(); index += CLEANUP_BATCH_SIZE) {
                final int end = Math.min(index + CLEANUP_BATCH_SIZE, changed.size());
                final List<UserDataCleanup.PropertiesRow> batch = changed.subList(index, end);
                chain = chain.thenCompose(
                        ignored -> this.dataHandler.executeBatch(this.usersTable, UPDATE_PROPERTIES, batch, wheres));
            }
            return chain.thenApply(ignored -> result);
        });
    }

    protected void synchronize(final SunUser fetched, final SunUser cached) {
        cached.updateFrom(fetched);
    }

    protected SunUser create(final UUID uuid, final String name, final InetAddress address) {
        final long timestamp = System.currentTimeMillis();
        final Map<CommandKey, Long> commandCooldowns = new ConcurrentHashMap<>();
        final Map<String, Object> properties = new ConcurrentHashMap<>();

        final SunUser user = new SunUser(uuid, name, timestamp, timestamp, address, commandCooldowns, properties);
        user.setFirstTimeJoined(true);
        return user;
    }

    public CompletableFuture<Player> loadTargetPlayer(final String playerName) {
        return this.loadTargetProfile(playerName).thenCompose(this::loadTargetPlayer);
    }

    public CompletableFuture<Player> loadTargetPlayer(final UserInfo profile) {
        return this.loadTargetPlayer(profile.id(), profile.name());
    }

    public CompletableFuture<Player> loadTargetPlayer(final SunUser user) {
        return this.loadTargetPlayer(user.getId(), user.getName());
    }

    public CompletableFuture<Player> loadTargetPlayer(final UUID id, final String name) {
        final Player target = Utils.getPlayer(id);
        if (target != null) {
            return CompletableFuture.completedFuture(target);
        }

        return this.dataHandler
                .supplyDb(() -> this.plugin.internals().map(nms -> nms.loadPlayerData(id, name)).orElse(null));
    }

    public CompletableFuture<UserInfo> loadTargetProfile(final String playerName) {
        final Player target = Utils.getPlayer(playerName);
        if (target != null) {
            return CompletableFuture.completedFuture(UserInfo.of(target));
        }

        final Optional<SunUser> cached = this.getRepository().getByName(playerName);
        if (cached.isPresent()) {
            final SunUser user = cached.get();
            return CompletableFuture.completedFuture(new UserInfo(user.getId(), user.getName()));
        }

        return this.loadProfile(playerName).thenApply(optional -> optional.orElse(null));
    }

    private void loadOnline() {
        for (final Player player : Players.getOnline()) {
            this.getOrFetch(player.getUniqueId()).thenAccept(optional -> optional.ifPresent(this::cachePermanent));
        }
    }

    private void synchronizeUserData() {
        this.dataHandler.addTableSync(this.getUsersTable(), resultSet -> {
            try {
                final SunUser user = this.getUserSelectStatement().map(resultSet);
                if (user == null) {
                    return;
                }
                if (!this.repository.contains(user.getId())) {
                    this.cacheTemporary(user);
                    return;
                }

                this.repository.getById(user.getId()).ifPresent(cached -> {
                    if (!cached.isDirty()) {
                        cached.updateFrom(user);
                    }
                });
            } catch (final SQLException exception) {
                exception.printStackTrace();
            }
        });

    }

    public void cacheTemporary(final SunUser user) {
        this.repository.addTemporary(user, CACHE_LIFETIME_TICKS);
    }

    public void cachePermanent(final SunUser user) {
        this.repository.addPermanent(user);
    }

    public void saveDirty() {
        final Set<SunUser> users = this.repository.getAll().stream()
                .filter(UserTemplate::isDirty)
                .peek(UserTemplate::markClean)
                .collect(Collectors.toSet());
        if (users.isEmpty()) {
            return;
        }

        this.update(users);
    }

    public final CompletableFuture<SunUser> getOrFetch(final Player player) {
        final UUID uuid = player.getUniqueId();

        final Optional<SunUser> byId = this.repository.getById(uuid);
        if (byId.isPresent()) {
            return CompletableFuture.completedFuture(byId.get());
        }

        return this.loadById(uuid).thenApply(fromDb -> {
            if (fromDb.isPresent()) {
                this.plugin
                        .warn("User data for '" + player.getName() + "' was present in DB, but not loaded in cache.");
                this.cachePermanent(fromDb.get());
                return fromDb.get();
            }

            final InetAddress address = Optional.ofNullable(player.getAddress())
                    .map(InetSocketAddress::getAddress)
                    .orElse(null);
            if (address == null) {
                throw new IllegalStateException("%s is not a real player?".formatted(player));
            }

            return this.create(uuid, player.getName(), address);
        });
    }

    public final CompletableFuture<Optional<SunUser>> getOrFetch(final String name) {
        final Player player = Players.getExactPlayer(name);
        if (player != null) {
            return this.getOrFetch(player.getUniqueId());
        }

        final Optional<SunUser> byName = this.repository.getByName(name);
        if (byName.isPresent()) {
            return CompletableFuture.completedFuture(byName);
        }

        return this.loadByName(name).thenApply(fromDb -> {
            fromDb.ifPresent(this::cacheTemporary);
            return fromDb;
        });
    }

    public final CompletableFuture<Optional<SunUser>> getOrFetch(final UUID uuid) {
        final Optional<SunUser> byId = this.repository.getById(uuid);
        if (byId.isPresent()) {
            return CompletableFuture.completedFuture(byId);
        }

        return this.loadById(uuid).thenApply(fromDb -> {
            fromDb.ifPresent(this::cacheTemporary);
            return fromDb;
        });
    }

    public final void createIfNotExist(final UUID uuid, final String name,
            final InetAddress address) {
        isExists(uuid).thenAccept(exists -> {
            if (!exists) {
                final SunUser user = create(uuid, name, address);
                cacheTemporary(user);
                insert(user);
            }
        });
    }

    public final CompletableFuture<Optional<SunUser>> loadByIdAsync(final UUID uuid) {
        return this.getOrFetch(uuid);
    }

    public final CompletableFuture<Optional<SunUser>> loadByNameAsync(final String name) {
        return this.getOrFetch(name);
    }

    public CompletableFuture<Set<SunUser>> getAll() {
        final Set<SunUser> users = this.repository.getAll();
        return this.loadAll().thenApply(loaded -> {
            loaded.stream()
                    .filter(user -> !this.repository.contains(user.getId()))
                    .forEach(users::add);
            return users;
        });
    }

    public CompletableFuture<List<SunUser>> loadAll() {
        return this.dataHandler.selectAny(this.getUsersTable(), this.getUserSelectStatement());
    }

    public CompletableFuture<List<UserInfo>> loadProfiles() {
        return this.dataHandler.selectAny(this.getUsersTable(), SelectStatement
                .builder(DataQueries.PROFILE_MAPPER)
                .column(this.getUserIdColumn(), this.getUserNameColumn())
                .build());
    }

    public CompletableFuture<Optional<SunUser>> loadByName(final String name) {
        return this.dataHandler.selectFirst(this.getUsersTable(), this.getUserSelectStatement(),
                Wheres.where(this.getUserNameColumn(), Operator.EQUALS_IGNORE_CASE, o -> name));
    }

    public CompletableFuture<Optional<SunUser>> loadById(final UUID uuid) {
        return this.dataHandler.selectFirst(this.getUsersTable(), this.getUserSelectStatement(),
                Wheres.whereUUID(this.getUserIdColumn(), o -> uuid));
    }

    public CompletableFuture<Boolean> isExists(final String name) {
        return this.dataHandler.contains(this.getUsersTable(),
                Wheres.where(this.getUserNameColumn(), Operator.EQUALS_IGNORE_CASE, o -> name));
    }

    public CompletableFuture<Boolean> isExists(final UUID uuid) {
        return this.dataHandler.contains(this.getUsersTable(),
                Wheres.whereUUID(this.getUserIdColumn(), o -> uuid));
    }

    public CompletableFuture<Void> update(final SunUser user) {
        return this.dataHandler.update(this.getUsersTable(), this.getUserUpdateStatement(), user,
                Wheres.whereUUID(this.getUserIdColumn(), UserTemplate::getId));
    }

    public CompletableFuture<Void> update(final Collection<SunUser> collection) {
        return this.dataHandler.update(this.getUsersTable(), this.getUserUpdateStatement(), collection,
                Wheres.whereUUID(this.getUserIdColumn(), UserTemplate::getId));
    }

    public CompletableFuture<Void> tinyUpdate(final SunUser user) {
        return this.dataHandler.update(this.getUsersTable(), this.getUserTinyUpdateStatement(), user,
                Wheres.whereUUID(this.getUserIdColumn(), UserTemplate::getId));
    }

    public CompletableFuture<Void> tinyUpdate(final Collection<SunUser> collection) {
        return this.dataHandler.update(this.getUsersTable(), this.getUserTinyUpdateStatement(), collection,
                Wheres.whereUUID(this.getUserIdColumn(), UserTemplate::getId));
    }

    public CompletableFuture<Void> insert(final SunUser user) {
        return this.dataHandler.insert(this.getUsersTable(), this.getUserInsertStatement(), user);
    }

    public CompletableFuture<Void> insert(final Collection<SunUser> collection) {
        return this.dataHandler.insert(this.getUsersTable(), this.getUserInsertStatement(), collection);
    }

    public CompletableFuture<Void> deleteByName(final String name) {
        return this.dataHandler.delete(this.getUsersTable(),
                Wheres.where(this.getUserNameColumn(), Operator.EQUALS_IGNORE_CASE, o -> name));
    }

    public CompletableFuture<Void> deleteById(final UUID uuid) {
        return this.dataHandler.delete(this.getUsersTable(),
                Wheres.whereUUID(this.getUserIdColumn(), o -> uuid));
    }
}

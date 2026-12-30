package su.nightexpress.sunlight.user;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.entity.Player;
import su.nightexpress.nightcore.bridge.scheduler.AdaptedTask;
import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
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
        this.dataHandler.createTable(this.usersTable).join();

        this.saveTask = this.plugin.scheduler().runTaskTimerAsync(this::saveDirty, 0L, this.settings.getSaveInterval());
        this.cleanTask = this.plugin.scheduler().runTaskTimerAsync(this.repository::cleanExpired, CACHE_LIFETIME_TICKS,
                CACHE_LIFETIME_TICKS);

        this.getAllProfiles().thenAccept(profiles -> profiles
                .forEach(userInfo -> this.repository.addNameIdMapping(userInfo.name(), userInfo.id())))
                .exceptionally(throwable -> {
                    this.plugin.error("[Users] Failed to preload user profiles: " + throwable.getMessage());
                    throwable.printStackTrace();
                    return null;
                });

        this.plugin.onPostLoad(() -> {
            this.loadOnline();
            this.synchronizeUserData();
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

    public Table getUsersTable() {
        return this.usersTable;
    }

    public Optional<SunUser> getCached(final Player player) {
        return this.repository.getById(player.getUniqueId());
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

    public Set<SunUser> getAllCached() {
        return this.repository.getAll();
    }

    protected SunUser create(final UUID uuid, final String name, final InetAddress address) {
        final SunUser user = new SunUser(uuid, name, address);
        user.setFirstTimeJoined(true);
        return user;
    }

    private void loadOnline() {
        for (final Player player : Players.getOnline()) {
            this.getOrFetch(player).thenAccept(this::cachePermanent).exceptionally(throwable -> {
                this.plugin.error(
                        "[Users] Failed to load online user '" + player.getName() + "': " + throwable.getMessage());
                throwable.printStackTrace();
                return null;
            });
        }
    }

    private void synchronizeUserData() {
        this.dataHandler.addTableSync(this.usersTable, resultSet -> {
            try {
                final SunUser user = DataQueries.SELECT_USER.map(resultSet);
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

        this.update(users).exceptionally(throwable -> {
            users.forEach(UserTemplate::markDirty);
            this.plugin.error("[Users] Failed to save dirty users: " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }

    public CompletableFuture<Player> getOrFetchPlayer(final String playerName) {
        final Player target = Utils.getPlayer(playerName);
        if (target != null) {
            return CompletableFuture.completedFuture(target);
        }

        final Optional<SunUser> cached = this.repository.getByName(playerName);
        if (cached.isPresent()) {
            return this.getOrFetchPlayer(cached.get().getId(), cached.get().getName());
        }

        return this.loadProfileByName(playerName).thenCompose(optional -> {
            if (optional.isEmpty()) {
                return CompletableFuture.completedFuture(null);
            }
            final UserInfo profile = optional.get();
            return this.getOrFetchPlayer(profile.id(), profile.name());
        });
    }

    public CompletableFuture<Player> getOrFetchPlayer(final UUID uuid) {
        final Player target = Utils.getPlayer(uuid);
        if (target != null) {
            return CompletableFuture.completedFuture(target);
        }

        final Optional<SunUser> cached = this.repository.getById(uuid);
        if (cached.isPresent()) {
            return this.getOrFetchPlayer(cached.get().getId(), cached.get().getName());
        }

        return this.loadProfileById(uuid).thenCompose(optional -> {
            if (optional.isEmpty()) {
                return CompletableFuture.completedFuture(null);
            }
            final UserInfo profile = optional.get();
            return this.getOrFetchPlayer(profile.id(), profile.name());
        });
    }

    public CompletableFuture<Player> getOrFetchPlayer(final SunUser user) {
        return this.getOrFetchPlayer(user.getId(), user.getName());
    }

    public CompletableFuture<Player> getOrFetchPlayer(final UserInfo profile) {
        return this.getOrFetchPlayer(profile.id(), profile.name());
    }

    public CompletableFuture<Player> getOrFetchPlayer(final UUID id, final String name) {
        final Player target = Utils.getPlayer(id);
        if (target != null) {
            return CompletableFuture.completedFuture(target);
        }

        return this.dataHandler
                .supplyDb(() -> this.plugin.internals().map(nms -> nms.loadPlayerData(id, name)).orElse(null));
    }

    public CompletableFuture<UserInfo> getOrFetchUserInfo(final String playerName) {
        final Player target = Utils.getPlayer(playerName);
        if (target != null) {
            return CompletableFuture.completedFuture(UserInfo.of(target));
        }

        final Optional<SunUser> cached = this.repository.getByName(playerName);
        if (cached.isPresent()) {
            return CompletableFuture.completedFuture(cached.get().toUserInfo());
        }

        return this.dataHandler.selectFirst(this.usersTable, DataQueries.SELECT_PROFILE,
                Wheres.where(UserColumns.NAME, Operator.EQUALS_IGNORE_CASE, o -> playerName))
                .thenApply(optional -> optional.orElse(null));
    }

    public final CompletableFuture<SunUser> getOrFetch(final Player player) {
        final UUID uuid = player.getUniqueId();

        final Optional<SunUser> byId = this.repository.getById(uuid);
        if (byId.isPresent()) {
            return CompletableFuture.completedFuture(byId.get());
        }

        return this.loadById(uuid).thenCompose(fromDb -> {
            if (fromDb.isPresent()) {
                this.cachePermanent(fromDb.get());
                return CompletableFuture.completedFuture(fromDb.get());
            }

            final InetAddress address = Optional.ofNullable(player.getAddress())
                    .map(InetSocketAddress::getAddress)
                    .orElse(null);
            final SunUser created = this.create(uuid, player.getName(), address);

            return this.insert(created)
                    .thenApply(ignored -> {
                        this.cachePermanent(created);
                        return created;
                    })
                    .exceptionallyCompose(throwable -> {
                        // Possible race with prelogin/another server: row may already exist.
                        this.plugin.warn("[Users] Insert-on-fetch failed for '" + player.getName() + "' (" + uuid
                                + "), attempting reload: " + throwable.getMessage());
                        return this.loadById(uuid).thenApply(existing -> {
                            if (existing.isPresent()) {
                                final SunUser resolved = existing.get();
                                this.cachePermanent(resolved);
                                return resolved;
                            }

                            this.plugin.error("[Users] User '" + player.getName() + "' (" + uuid
                                    + ") could not be inserted or reloaded after insert failure.");
                            this.cachePermanent(created);
                            return created;
                        });
                    });
        });
    }

    public final CompletableFuture<Optional<SunUser>> getOrFetch(final String name) {
        final Player player = Players.getExactPlayer(name);
        if (player != null) {
            return this.getOrFetch(player).thenApply(Optional::of);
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
        final Player player = Utils.getPlayer(uuid);
        if (player != null) {
            return this.getOrFetch(player).thenApply(Optional::of);
        }

        final Optional<SunUser> byId = this.repository.getById(uuid);
        if (byId.isPresent()) {
            return CompletableFuture.completedFuture(byId);
        }

        return this.loadById(uuid).thenApply(fromDb -> {
            fromDb.ifPresent(this::cacheTemporary);
            return fromDb;
        });
    }

    public final CompletableFuture<Void> createIfNotExist(final UUID uuid, final String name,
            final InetAddress address) {
        return this.isExists(uuid).thenCompose(exists -> {
            if (exists) {
                return CompletableFuture.completedFuture(null);
            }

            final SunUser user = this.create(uuid, name, address);
            return this.insert(user)
                    .thenRun(() -> this.cacheTemporary(user))
                    .exceptionallyCompose(throwable -> {
                        // Possible race: another thread/server inserted the same UUID first.
                        this.plugin.warn("[Users] Insert failed for '" + name + "' (" + uuid + "), attempting reload: "
                                + throwable.getMessage());
                        return this.loadById(uuid).thenAccept(existing -> {
                            if (existing.isPresent()) {
                                this.cacheTemporary(existing.get());
                                return;
                            }
                            this.plugin.error(
                                    "[Users] User '" + name + "' (" + uuid + ") could not be inserted or reloaded.");
                            throw new RuntimeException(throwable);
                        });
                    });
        });
    }

    public CompletableFuture<List<SunUser>> getAllUsers() {
        return this.dataHandler.selectAny(this.usersTable, DataQueries.SELECT_USER);
    }

    public CompletableFuture<List<UserInfo>> getAllProfiles() {
        return this.dataHandler.selectAny(this.usersTable, SelectStatement
                .builder(DataQueries.PROFILE_MAPPER)
                .column(UserColumns.UUID,
                        UserColumns.NAME)
                .build());
    }

    public CompletableFuture<Optional<SunUser>> loadByName(final String name) {
        return this.dataHandler.selectFirst(this.usersTable,
                DataQueries.SELECT_USER,
                Wheres.where(UserColumns.NAME, Operator.EQUALS_IGNORE_CASE, o -> name));
    }

    public CompletableFuture<Optional<SunUser>> loadById(final UUID uuid) {
        return this.dataHandler.selectFirst(this.usersTable,
                DataQueries.SELECT_USER,
                Wheres.whereUUID(UserColumns.UUID, o -> uuid));
    }

    public CompletableFuture<Optional<UserInfo>> loadProfileByName(final String name) {
        return this.dataHandler.selectFirst(this.usersTable,
                DataQueries.SELECT_PROFILE,
                Wheres.where(UserColumns.NAME, Operator.EQUALS_IGNORE_CASE, o -> name));
    }

    public CompletableFuture<Optional<UserInfo>> loadProfileById(final UUID uuid) {
        return this.dataHandler.selectFirst(this.usersTable,
                DataQueries.SELECT_PROFILE,
                Wheres.whereUUID(UserColumns.UUID, o -> uuid));
    }

    public CompletableFuture<Boolean> isExists(final String name) {
        return this.dataHandler.contains(this.usersTable,
                Wheres.where(UserColumns.NAME, Operator.EQUALS_IGNORE_CASE, o -> name));
    }

    public CompletableFuture<Boolean> isExists(final UUID uuid) {
        return this.dataHandler.contains(this.usersTable,
                Wheres.whereUUID(UserColumns.UUID, o -> uuid));
    }

    public CompletableFuture<Void> update(final SunUser user) {
        return this.dataHandler.update(this.usersTable,
                DataQueries.UPDATE_USER, user,
                Wheres.whereUUID(UserColumns.UUID, UserTemplate::getId));
    }

    public CompletableFuture<Void> update(final Collection<SunUser> collection) {
        return this.dataHandler.update(this.usersTable,
                DataQueries.UPDATE_USER, collection,
                Wheres.whereUUID(UserColumns.UUID, UserTemplate::getId));
    }

    public CompletableFuture<Void> tinyUpdate(final SunUser user) {
        return this.dataHandler.update(this.usersTable, DataQueries.UPDATE_USER_TINY, user,
                Wheres.whereUUID(UserColumns.UUID, UserTemplate::getId));
    }

    public CompletableFuture<Void> tinyUpdate(final Collection<SunUser> collection) {
        return this.dataHandler.update(this.usersTable, DataQueries.UPDATE_USER_TINY, collection,
                Wheres.whereUUID(UserColumns.UUID, UserTemplate::getId));
    }

    public CompletableFuture<Void> insert(final SunUser user) {
        return this.dataHandler.insert(this.usersTable, DataQueries.INSERT_USER, user);
    }

    public CompletableFuture<Void> insert(final Collection<SunUser> collection) {
        return this.dataHandler.insert(this.usersTable, DataQueries.INSERT_USER, collection);
    }

    public CompletableFuture<Void> deleteByName(final String name) {
        return this.dataHandler.delete(this.usersTable,
                Wheres.where(UserColumns.NAME, Operator.EQUALS_IGNORE_CASE, o -> name));
    }

    public CompletableFuture<Void> deleteById(final UUID uuid) {
        return this.dataHandler.delete(this.usersTable,
                Wheres.whereUUID(UserColumns.UUID, o -> uuid));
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
}

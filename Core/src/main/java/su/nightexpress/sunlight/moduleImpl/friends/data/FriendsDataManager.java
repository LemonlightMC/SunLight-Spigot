package su.nightexpress.sunlight.moduleImpl.friends.data;

import org.jetbrains.annotations.NotNull;

import su.nightexpress.nightcore.db.statement.RowMapper;
import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.statement.template.InsertStatement;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.nightcore.db.statement.template.UpdateStatement;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.friends.FriendsModule;
import su.nightexpress.sunlight.moduleImpl.friends.repository.BlockRecord;
import su.nightexpress.sunlight.moduleImpl.friends.repository.FriendRecord;
import su.nightexpress.sunlight.user.SunUser;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import static su.nightexpress.sunlight.moduleImpl.friends.data.FriendsColumns.*;

public class FriendsDataManager {

    private final DataHandler dataHandler;
    private final FriendsModule module;

    private Table tableFriends;
    private Table tableBlocks;

    public FriendsDataManager(final DataHandler dataHandler, final FriendsModule module) {
        this.dataHandler = dataHandler;
        this.module = module;
    }

    public void init(final String tablePrefix) {
        this.tableFriends = Table.builder(tablePrefix + "_relations")
                .withColumn(OWNER_ID, OWNER_NAME, FRIEND_ID, FRIEND_NAME, CREATE_DATE, FAVORITE)
                .build();

        this.tableBlocks = Table.builder(tablePrefix + "_blocks")
                .withColumn(BLOCKER_ID, BLOCKER_NAME, BLOCKED_ID, BLOCKED_NAME, BLOCK_CREATE_DATE)
                .build();

        this.dataHandler.createTable(this.tableFriends);
        this.dataHandler.createTable(this.tableBlocks);

        this.dataHandler.addTableSync(this.tableFriends, this::syncFriend);
        this.dataHandler.addTableSync(this.tableBlocks, this::syncBlock);
    }

    private SunUser resolveUser(UUID userId, String name) {
        if (userId == null) {
            return null;
        }

        final SunUser cached = this.module.userManager().getRepository().getById(userId).orElse(null);
        if (cached != null) {
            if (name != null && !name.isBlank() && !name.equalsIgnoreCase(cached.getName())) {
                cached.setName(name);
            }
            return cached;
        }

        final String safeName = (name == null || name.isBlank()) ? "Unknown" : name;
        final long now = System.currentTimeMillis();
        return new SunUser(userId, safeName, now, 0L, null, new ConcurrentHashMap<>(), new ConcurrentHashMap<>());
    }

    private final RowMapper<FriendRecord> FRIEND_LOADER = resultSet -> {
        try {
            final UUID ownerId = readUuid(resultSet, OWNER_ID.getName());
            final UUID friendId = readUuid(resultSet, FRIEND_ID.getName());

            if (ownerId == null || friendId == null || ownerId.equals(friendId)) {
                return null;
            }

            final String ownerName = resultSet.getString(OWNER_NAME.getName());
            final String friendName = resultSet.getString(FRIEND_NAME.getName());
            final SunUser owner = this.resolveUser(ownerId, ownerName);
            final SunUser friend = this.resolveUser(friendId, friendName);
            if (owner == null || friend == null) {
                return null;
            }

            return new FriendRecord(
                    owner,
                    friend,
                    resultSet.getLong(CREATE_DATE.getName()),
                    resultSet.getBoolean(FAVORITE.getName()));
        } catch (final SQLException exception) {
            exception.printStackTrace();
            return null;
        }
    };

    private final RowMapper<BlockRecord> BLOCK_LOADER = resultSet -> {
        try {
            final UUID blockerId = readUuid(resultSet, BLOCKER_ID.getName());
            final UUID blockedId = readUuid(resultSet, BLOCKED_ID.getName());
            final String blockerName = resultSet.getString(BLOCKER_NAME.getName());
            final String blockedName = resultSet.getString(BLOCKED_NAME.getName());

            if (blockerId == null || blockedId == null || blockerId.equals(blockedId)) {
                return null;
            }

            final SunUser blocker = this.resolveUser(blockerId, blockerName);
            final SunUser blocked = this.resolveUser(blockedId, blockedName);
            if (blocker == null || blocked == null) {
                return null;
            }

            return new BlockRecord(
                    blocker,
                    blocked,
                    resultSet.getLong(BLOCK_CREATE_DATE.getName()));
        } catch (final SQLException exception) {
            exception.printStackTrace();
            return null;
        }
    };

    private final SelectStatement<FriendRecord> SELECT_FRIEND = SelectStatement
            .builder(FRIEND_LOADER)
            .build();

    private final SelectStatement<BlockRecord> SELECT_BLOCK = SelectStatement
            .builder(BLOCK_LOADER)
            .build();

    private static final InsertStatement<FriendRecord> INSERT_FRIEND = InsertStatement
            .builder(FriendRecord.class)
            .setUUID(OWNER_ID, FriendRecord::getOwnerId)
            .setString(OWNER_NAME, FriendRecord::getOwnerName)
            .setUUID(FRIEND_ID, FriendRecord::getFriendId)
            .setString(FRIEND_NAME, FriendRecord::getFriendName)
            .setLong(CREATE_DATE, FriendRecord::getCreateDate)
            .setBoolean(FAVORITE, FriendRecord::isFavorite)
            .updateOnConflict()
            .build();

    private static final UpdateStatement<FriendRecord> UPDATE_FRIEND = UpdateStatement
            .builder(FriendRecord.class)
            .setString(OWNER_NAME, FriendRecord::getOwnerName)
            .setString(FRIEND_NAME, FriendRecord::getFriendName)
            .setLong(CREATE_DATE, FriendRecord::getCreateDate)
            .setBoolean(FAVORITE, FriendRecord::isFavorite)
            .build();

    private static final InsertStatement<BlockRecord> INSERT_BLOCK = InsertStatement
            .builder(BlockRecord.class)
            .setUUID(BLOCKER_ID, BlockRecord::getBlockerId)
            .setString(BLOCKER_NAME, record -> record.getBlocker().getName())
            .setUUID(BLOCKED_ID, BlockRecord::getBlockedId)
            .setString(BLOCKED_NAME, record -> record.getBlocked().getName())
            .setLong(BLOCK_CREATE_DATE, BlockRecord::getCreateDate)
            .updateOnConflict()
            .build();

    private void syncFriend(final ResultSet resultSet) {
        try {
            final FriendRecord record = FRIEND_LOADER.map(resultSet);
            if (record == null) {
                return;
            }
            this.module.repository().upsert(record);
        } catch (final SQLException exception) {
            exception.printStackTrace();
        }
    }

    private void syncBlock(final ResultSet resultSet) {
        try {
            final BlockRecord block = BLOCK_LOADER.map(resultSet);
            if (block == null) {
                return;
            }
            this.module.repository().upsertBlock(block);
        } catch (final SQLException exception) {
            exception.printStackTrace();
        }
    }

    // Friendships

    public CompletableFuture<List<FriendRecord>> getFriends() {
        return this.dataHandler.selectAny(this.tableFriends, SELECT_FRIEND);
    }

    public CompletableFuture<List<FriendRecord>> getFriends(final UUID ownerId) {
        return this.dataHandler.selectWhere(this.tableFriends, SELECT_FRIEND,
                Wheres.whereUUID(OWNER_ID, o -> ownerId));
    }

    /**
     * Re-reads one row and reports whether it is still there.
     * <p>
     * This is the cross-server half of the friendship guard: another server in the
     * same sync window may already have made them friends, in which case this
     * server's own row would
     * be a duplicate.
     */
    public CompletableFuture<Boolean> existsInDatabase(final UUID ownerId, final UUID friendId) {
        return this.dataHandler.selectFirst(this.tableFriends, SELECT_FRIEND,
                Wheres.whereUUID(OWNER_ID, o -> ownerId)
                        .and(FRIEND_ID, Operator.EQUALS, o -> friendId.toString()))
                .thenApply(java.util.Optional::isPresent);
    }

    public CompletableFuture<Void> insertFriend(final FriendRecord record) {
        return this.dataHandler.insert(this.tableFriends, INSERT_FRIEND, record);
    }

    public CompletableFuture<Void> updateFriend(final FriendRecord friend) {
        return this.dataHandler.update(this.tableFriends, UPDATE_FRIEND, friend,
                Wheres.whereUUID(OWNER_ID, FriendRecord::getOwnerId)
                        .and(FRIEND_ID, Operator.EQUALS, record -> friend.getFriendId().toString()));
    }

    public CompletableFuture<Void> deleteFriend(final FriendRecord record) {
        return this.dataHandler.delete(this.tableFriends,
                Wheres.whereUUID(OWNER_ID, o -> record.getOwnerId())
                        .and(FRIEND_ID, Operator.EQUALS, o -> record.getFriendId().toString()));
    }

    public CompletableFuture<Void> deleteFriends(final UUID ownerId) {
        return this.dataHandler.delete(this.tableFriends, Wheres.whereUUID(OWNER_ID, o -> ownerId));
    }

    public CompletableFuture<Void> deleteFriends(final String ownerName) {
        return this.dataHandler.delete(this.tableFriends,
                Wheres.where(OWNER_NAME, Operator.EQUALS_IGNORE_CASE, o -> ownerName));
    }

    // Blocks

    public CompletableFuture<List<BlockRecord>> getBlocks() {
        return this.dataHandler.selectAny(this.tableBlocks, SELECT_BLOCK);
    }

    public CompletableFuture<List<BlockRecord>> getBlocks(final UUID blockerId) {
        return this.dataHandler.selectWhere(this.tableBlocks, SELECT_BLOCK,
                Wheres.whereUUID(BLOCKER_ID, o -> blockerId));
    }

    public CompletableFuture<Boolean> existsBlockInDatabase(final UUID blockerId, final UUID blockedId) {
        return this.dataHandler.selectFirst(this.tableBlocks, SELECT_BLOCK,
                Wheres.whereUUID(BLOCKER_ID, o -> blockerId)
                        .and(BLOCKED_ID, Operator.EQUALS, o -> blockedId.toString()))
                .thenApply(java.util.Optional::isPresent);
    }

    public CompletableFuture<Void> insertBlock(final BlockRecord block) {
        return this.dataHandler.insert(this.tableBlocks, INSERT_BLOCK, block);
    }

    public CompletableFuture<Void> deleteBlock(final BlockRecord block) {
        return this.dataHandler.delete(this.tableBlocks,
                Wheres.whereUUID(BLOCKER_ID, o -> block.getBlockerId())
                        .and(BLOCKED_ID, Operator.EQUALS, o -> block.getBlockedId().toString()));
    }

    public CompletableFuture<Void> deleteBlocks(final UUID blockerId) {
        return this.dataHandler.delete(this.tableBlocks, Wheres.whereUUID(BLOCKER_ID, o -> blockerId));
    }

    /**
     * Drops rows naming a player who no longer has a user record, so a deleted
     * account does not leave a friendship that nothing can ever resolve again.
     * <p>
     * Off by default, because the users table is not the only record of a player: a
     * row may name somebody whose user record is written by another server in the
     * same sync
     * window. Turning this on is only safe on a single-server setup.
     */
    public CompletableFuture<Void> purgeOrphans() {
        return this.getFriends().thenCompose(friends -> {
            CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
            for (final FriendRecord record : friends) {
                chain = chain.thenCompose(ignored -> this.isOrphan(record.getOwnerId())
                        .thenCompose(ownerOrphan -> ownerOrphan
                                ? CompletableFuture.completedFuture(true)
                                : this.isOrphan(record.getFriendId()))
                        .thenCompose(orphan -> {
                            if (!orphan) {
                                return CompletableFuture.completedFuture(null);
                            }
                            return this.dataHandler.delete(this.tableFriends,
                                    Wheres.whereUUID(OWNER_ID, o -> record.getOwnerId())
                                            .and(FRIEND_ID, Operator.EQUALS, o -> record.getFriendId().toString()));
                        }));
            }
            return chain;
        }).thenCompose(ignored -> this.getBlocks()).thenCompose(blocks -> {
            CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
            for (final BlockRecord block : blocks) {
                chain = chain.thenCompose(ignored2 -> this.isOrphan(block.getBlockerId())
                        .thenCompose(blockerOrphan -> blockerOrphan
                                ? CompletableFuture.completedFuture(true)
                                : this.isOrphan(block.getBlockedId()))
                        .thenCompose(orphan -> {
                            if (!orphan) {
                                return CompletableFuture.completedFuture(null);
                            }
                            return this.dataHandler.delete(this.tableBlocks,
                                    Wheres.whereUUID(BLOCKER_ID, o -> block.getBlockerId())
                                            .and(BLOCKED_ID, Operator.EQUALS, o -> block.getBlockedId().toString()));
                        }));
            }
            return chain;
        });
    }

    private CompletableFuture<Boolean> isOrphan(@NotNull final UUID playerId) {
        return this.module.userManager().isExists(playerId).thenApply(exists -> !exists);
    }

    /**
     * Reads a uuid column that may be null, which is what the nullable-column reads
     * look like across SQLite and MySQL alike.
     */
    private static UUID readUuid(final ResultSet resultSet, final String column) throws SQLException {
        final String raw = resultSet.getString(column);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (final IllegalArgumentException exception) {
            return null;
        }
    }

}

package su.nightexpress.sunlight.moduleImpl.playtime.data;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.sunlight.data.DataHandler;

/**
 * Owns the {@code <prefix>_playtime_days} table. Rows are keyed by player and
 * epoch day, so the whole history of one player is a single range query and a
 * prune is a single range delete.
 */
public class PlaytimeDayDataManager {

    private final DataHandler dataHandler;

    private Table table;

    public PlaytimeDayDataManager(DataHandler dataHandler) {
        this.dataHandler = dataHandler;
    }

    public CompletableFuture<Void> init() {
        this.table = Table.builder(this.dataHandler.tablePrefix() + "_playtime_days")
                .withColumn(PlaytimeDayColumns.PLAYER_ID, PlaytimeDayColumns.DAY, PlaytimeDayColumns.MILLIS)
                .build();
        return this.dataHandler.createTable(this.table);
    }

    public CompletableFuture<List<PlaytimeDay>> load(UUID playerId) {
        Wheres<Object> wheres = Wheres.whereUUID(PlaytimeDayColumns.PLAYER_ID, o -> playerId);
        return this.dataHandler.selectWhere(this.table,
                SelectStatement.builder(PlaytimeDayQueries.ROW_MAPPER).build(), wheres);
    }

    /**
     * Rows of every player on or after {@code fromDay}. One query serves the
     * whole leaderboard, which is why it is not split per player.
     */
    public CompletableFuture<List<PlaytimeDay>> loadSince(long fromDay) {
        Wheres<Object> wheres = Wheres.where(PlaytimeDayColumns.DAY, Operator.GREATER_OR_EQUAL, o -> fromDay);
        return this.dataHandler.selectWhere(this.table,
                SelectStatement.builder(PlaytimeDayQueries.ROW_MAPPER).build(), wheres);
    }

    public CompletableFuture<Void> save(Collection<PlaytimeDay> rows) {
        if (rows.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> this.dataHandler.insert(this.table, PlaytimeDayQueries.UPSERT, rows));
    }

    public CompletableFuture<Void> deleteOlderThan(UUID playerId, long cutoffDay) {
        Wheres<Object> wheres = Wheres.whereUUID(PlaytimeDayColumns.PLAYER_ID, o -> playerId)
                .and(PlaytimeDayColumns.DAY, Operator.SMALLER, o -> cutoffDay);
        return this.dataHandler.runDb(() -> this.dataHandler.delete(this.table, wheres));
    }

    public CompletableFuture<Void> deleteRange(UUID playerId, long fromDay, long toDay) {
        Wheres<Object> wheres = Wheres.whereUUID(PlaytimeDayColumns.PLAYER_ID, o -> playerId)
                .and(PlaytimeDayColumns.DAY, Operator.GREATER_OR_EQUAL, o -> fromDay)
                .and(PlaytimeDayColumns.DAY, Operator.SMALLER_OR_EQUAL, o -> toDay);
        return this.dataHandler.runDb(() -> this.dataHandler.delete(this.table, wheres));
    }

    public CompletableFuture<Void> deleteAll(UUID playerId) {
        Wheres<Object> wheres = Wheres.whereUUID(PlaytimeDayColumns.PLAYER_ID, o -> playerId);
        return this.dataHandler.runDb(() -> this.dataHandler.delete(this.table, wheres));
    }
}

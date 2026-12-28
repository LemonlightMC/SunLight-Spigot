package su.nightexpress.sunlight.moduleImpl.homes.data;

import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.homes.HomesModule;
import su.nightexpress.sunlight.moduleImpl.homes.impl.Home;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class HomeDataManager {

    // private final HomesModule module;
    private final DataHandler dataHandler;

    private Table tableHomes;

    public HomeDataManager(HomesModule module, DataHandler dataHandler) {
        // this.module = module;
        this.dataHandler = dataHandler;
    }

    public void init() {
        this.tableHomes = Table.builder(this.dataHandler.tablePrefix() + "_homes")
                .withColumn(HomeColumns.ID)
                .withColumn(HomeColumns.OWNER_ID)
                .withColumn(HomeColumns.OWNER_NAME)
                .withColumn(HomeColumns.NAME)
                .withColumn(HomeColumns.ICON_ID)
                .withColumn(HomeColumns.POSITION)
                .withColumn(HomeColumns.WORLD)
                .withColumn(HomeColumns.TYPE)
                .withColumn(HomeColumns.INVITED_PLAYERS)
                .withColumn(HomeColumns.FAVORITE)
                .build();

        // Sync boundary: schema migration must complete during module init (caller not in this refactor scope).
        this.dataHandler.createTable(this.tableHomes)
                .thenCompose(ignored -> this.dataHandler.dropColumn(this.tableHomes, "isRespawnPoint"))
                .thenCompose(ignored -> this.dataHandler.hasColumn(this.tableHomes, HomeColumns.LOCATION))
                .thenCompose(hasLocation -> {
                    if (!hasLocation) {
                        return CompletableFuture.completedFuture(null);
                    }
                    return this.dataHandler.selectAny(this.tableHomes,
                                    SelectStatement.builder(HomesQueries.OLD_HOME_ROW_MAPPER).build())
                            .thenCompose(this::saveHomes)
                            .thenCompose(ignored -> this.dataHandler.dropColumn(this.tableHomes, HomeColumns.LOCATION.getName()));
                })
                .join();
    }

    public CompletableFuture<List<Home>> getHomes() {
        return this.dataHandler.selectAny(this.tableHomes,
                SelectStatement.builder(HomesQueries.HOME_ROW_MAPPER).build());
    }

    public CompletableFuture<List<Home>> getHomes(UUID id) {
        return this.dataHandler.selectWhere(this.tableHomes,
                SelectStatement.builder(HomesQueries.HOME_ROW_MAPPER).build(),
                Wheres.where(HomeColumns.OWNER_ID, Operator.EQUALS, o -> id));
    }

    public CompletableFuture<Void> addHome(Home home) {
        return this.dataHandler.runDb(() -> this.dataHandler.insert(this.tableHomes, HomesQueries.HOME_INSERT, home));
    }

    public CompletableFuture<Void> saveHomes(Collection<Home> homes) {
        return this.dataHandler.runDb(() -> this.dataHandler.update(this.tableHomes, HomesQueries.HOME_UPDATE, homes,
                Wheres.where(HomeColumns.ID, Operator.EQUALS, Home::getId)
                        .and(HomeColumns.OWNER_ID, Operator.EQUALS, home -> home.getOwner().id().toString())));
    }

    public CompletableFuture<Void> deleteHome(Home home) {
        return this.deleteHome(home.getOwner().id(), home.getId());
    }

    public CompletableFuture<Void> deleteHomes(UUID userId) {
        return this.dataHandler.runDb(
                () -> this.dataHandler.delete(this.tableHomes, Wheres.whereUUID(HomeColumns.OWNER_ID, o -> userId)));
    }

    public CompletableFuture<Void> deleteHomes(String userName) {
        return this.dataHandler.runDb(() -> this.dataHandler.delete(this.tableHomes,
                Wheres.where(HomeColumns.OWNER_NAME, Operator.EQUALS_IGNORE_CASE, o -> userName)));
    }

    public CompletableFuture<Void> deleteHome(UUID ownerId, String homeId) {
        return this.dataHandler.runDb(() -> this.dataHandler.delete(this.tableHomes,
                Wheres.where(HomeColumns.ID, Operator.EQUALS, o -> homeId)
                        .and(HomeColumns.OWNER_ID, Operator.EQUALS, o -> ownerId.toString())));
    }
}

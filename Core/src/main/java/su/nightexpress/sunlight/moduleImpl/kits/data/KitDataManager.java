package su.nightexpress.sunlight.moduleImpl.kits.data;

import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.sunlight.data.DataHandler;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class KitDataManager {

    private final DataHandler dataHandler;

    private Table dataTable;

    public KitDataManager(DataHandler dataHandler) {
        this.dataHandler = dataHandler;
    }

    public void init() {
        this.dataTable = Table.builder(this.dataHandler.tablePrefix() + "_kit_data")
                .withColumn(KitDataColumns.PLAYER_ID)
                .withColumn(KitDataColumns.KIT_ID)
                .withColumn(KitDataColumns.COOLDOWN_DATE)
                // .foreignKey(KitDataColumns.PLAYER_ID, this.dataHandler.getUsersTable(),
                // UserColumns.UUID)
                .build();

        // Sync boundary: schema setup must complete during module init (caller not in this refactor scope).
        this.dataHandler.createTable(this.dataTable).join();
    }

    public CompletableFuture<List<KitData>> loadData() {
        return this.dataHandler.selectAny(this.dataTable,
                SelectStatement.builder(KitDataQueries.KIT_DATA_ROW_MAPPER).build());
    }

    public CompletableFuture<Void> addData(KitData data) {
        return this.dataHandler.insert(this.dataTable, KitDataQueries.KIT_DATA_INSERT_STATEMENT, data);
    }

    public CompletableFuture<Void> saveData(Collection<KitData> data) {
        return this.dataHandler.insert(this.dataTable, KitDataQueries.KIT_DATA_INSERT_STATEMENT, data);
    }

    public CompletableFuture<Void> deleteData(String kitId) {
        Wheres<Object> wheres = Wheres.where(KitDataColumns.KIT_ID, Operator.EQUALS_IGNORE_CASE, o -> kitId);
        return this.dataHandler.delete(this.dataTable, wheres);
    }
}

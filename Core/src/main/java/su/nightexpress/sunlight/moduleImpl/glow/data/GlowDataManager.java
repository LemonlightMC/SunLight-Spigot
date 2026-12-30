package su.nightexpress.sunlight.moduleImpl.glow.data;

import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.statement.template.InsertStatement;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.glow.impl.GlowEffect;

import java.sql.ResultSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class GlowDataManager {

    private final DataHandler dataHandler;
    private final Table table;

    private static final SelectStatement<GlowEffect> SELECT_EFFECTS = SelectStatement
            .builder(GlowDataManager::mapEffect)
            .column(GlowTables.COL_EFFECT_ID)
            .column(GlowTables.COL_NAME)
            .column(GlowTables.COL_MATERIAL)
            .column(GlowTables.COL_PHASES)
            .build();

    public GlowDataManager(DataHandler dataHandler) {
        this.dataHandler = dataHandler;
        this.table = Table.builder(dataHandler.tablePrefix() + "_glow_effects")
                .withColumn(GlowTables.COL_PLAYER_ID)
                .withColumn(GlowTables.COL_EFFECT_ID)
                .withColumn(GlowTables.COL_NAME)
                .withColumn(GlowTables.COL_MATERIAL)
                .withColumn(GlowTables.COL_PHASES)
                .build();
    }

    public void init() {
        this.dataHandler.createTable(this.table).join();
    }

    public CompletableFuture<List<GlowEffect>> loadEffects(UUID playerId) {
        return this.dataHandler.selectWhere(this.table, SELECT_EFFECTS,
                Wheres.whereUUID(GlowTables.COL_PLAYER_ID, o -> playerId));
    }

    public CompletableFuture<Void> saveEffect(UUID playerId, GlowEffect effect) {
        return this.dataHandler.runDb(() -> {
            // Replace existing row for (playerId, effectId).
            this.dataHandler.delete(this.table,
                    Wheres.whereUUID(GlowTables.COL_PLAYER_ID, o -> playerId)
                            .and(GlowTables.COL_EFFECT_ID, Operator.EQUALS, o -> effect.id()));
            this.dataHandler.insert(this.table, insertStatement(playerId), effect);
        });
    }

    public CompletableFuture<Void> deleteEffect(UUID playerId, String effectId) {
        return this.dataHandler.runDb(() -> this.dataHandler.delete(this.table,
                Wheres.whereUUID(GlowTables.COL_PLAYER_ID, o -> playerId)
                        .and(GlowTables.COL_EFFECT_ID, Operator.EQUALS, o -> effectId)));
    }

    public CompletableFuture<Void> deleteAll(UUID playerId) {
        return this.dataHandler.runDb(() -> this.dataHandler.delete(this.table,
                Wheres.whereUUID(GlowTables.COL_PLAYER_ID, o -> playerId)));
    }

    private static InsertStatement<GlowEffect> insertStatement(UUID playerId) {
        return InsertStatement.<GlowEffect>builder()
                .setUUID(GlowTables.COL_PLAYER_ID, effect -> playerId)
                .setString(GlowTables.COL_EFFECT_ID, GlowEffect::id)
                .setString(GlowTables.COL_NAME, GlowEffect::name)
                .setString(GlowTables.COL_MATERIAL, effect -> effect.material() == null ? "" : effect.material().name())
                .setString(GlowTables.COL_PHASES, GlowEffect::encodePhases)
                .build();
    }

    private static GlowEffect mapEffect(ResultSet resultSet) throws java.sql.SQLException {
        final String effectId = resultSet.getString(GlowTables.COL_EFFECT_ID.getName());
        final String name = resultSet.getString(GlowTables.COL_NAME.getName());
        final String material = resultSet.getString(GlowTables.COL_MATERIAL.getName());
        final String phases = resultSet.getString(GlowTables.COL_PHASES.getName());
        return GlowEffect.parse(effectId, name, material, phases);
    }
}

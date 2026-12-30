package su.nightexpress.sunlight.moduleImpl.glow.data;

import su.nightexpress.nightcore.db.column.Column;

import java.util.UUID;

public final class GlowTables {

    public static final Column<UUID> COL_PLAYER_ID = Column.uuidType("playerId").primaryKey().build();
    public static final Column<String> COL_EFFECT_ID = Column.mediumText("effectId").primaryKey().build();
    public static final Column<String> COL_NAME = Column.mediumText("name").build();
    public static final Column<String> COL_MATERIAL = Column.mediumText("material").build();
    public static final Column<String> COL_PHASES = Column.mediumText("phases").build();

    private GlowTables() {
    }
}

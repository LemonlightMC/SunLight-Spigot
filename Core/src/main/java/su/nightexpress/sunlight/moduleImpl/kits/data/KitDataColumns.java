package su.nightexpress.sunlight.moduleImpl.kits.data;

import su.nightexpress.nightcore.db.column.Column;

import java.util.UUID;

public class KitDataColumns {

    public static final Column<UUID>   PLAYER_ID     = Column.uuidType("playerId").primaryKey().build();
    public static final Column<String> KIT_ID        = Column.stringType("kitId", 64).primaryKey().build();
    public static final Column<Long>   COOLDOWN_DATE = Column.longType("cooldownDate").build();
}

package su.nightexpress.sunlight.moduleImpl.bans.data;

import su.nightexpress.nightcore.db.column.Column;
import su.nightexpress.nightcore.db.statement.condition.Operator;
import su.nightexpress.nightcore.db.statement.condition.Wheres;
import su.nightexpress.nightcore.db.table.Table;
import su.nightexpress.sunlight.utils.TimeUtil;
import su.nightexpress.sunlight.SunLightPlugin;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.bans.BansModule;
import su.nightexpress.sunlight.moduleImpl.bans.punishment.*;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class BansDataManager {

    static final Column<UUID> COLUMN_BAN_ID = Column.uuidType("banId").primaryKey().build();
    static final Column<String> COLUMN_TYPE = Column.stringType("type", 32).build();
    static final Column<String> COLUMN_REASON = Column.mediumText("reason").build();
    static final Column<String> COLUMN_ADMIN = Column.stringType("admin", 64).build();
    static final Column<Long> COLUMN_DURATION = Column.longType("duration").build();
    static final Column<Long> COLUMN_CREATE_DATE = Column.longType("createDate").build();
    static final Column<Long> COLUMN_EXPIRE_DATE = Column.longType("expireDate").build();
    static final Column<Boolean> COLUMN_ACTIVE = Column.booleanType("active").build();

    static final Column<String> COLUMN_ADDRESS = Column.stringType("address", 16).build();
    static final Column<UUID> COLUMN_PLAYER_ID = Column.uuidType("playerId").build();
    static final Column<String> COLUMN_PLAYER_NAME = Column.stringType("playerName", 32).build();

    // private final SunLightPlugin plugin;
    private final DataHandler dataHandler;
    private final BansModule module;

    private Table tableBannedPlayers;
    private Table tableBannedIPs;

    public BansDataManager(SunLightPlugin plugin, DataHandler dataHandler, BansModule module) {
        // this.plugin = plugin;
        this.dataHandler = dataHandler;
        this.module = module;
    }

    public void init(String tablePrefix) {
        this.tableBannedPlayers = Table.builder(tablePrefix + "_banned_players")
                .withColumn(
                        COLUMN_BAN_ID,
                        COLUMN_TYPE,
                        COLUMN_PLAYER_ID,
                        COLUMN_PLAYER_NAME,
                        COLUMN_REASON,
                        COLUMN_ADMIN,
                        COLUMN_DURATION,
                        COLUMN_CREATE_DATE,
                        COLUMN_EXPIRE_DATE,
                        COLUMN_ACTIVE)
                .build();

        this.tableBannedIPs = Table.builder(tablePrefix + "_banned_inets")
                .withColumn(
                        COLUMN_BAN_ID,
                        COLUMN_TYPE,
                        COLUMN_ADDRESS,
                        COLUMN_REASON,
                        COLUMN_ADMIN,
                        COLUMN_DURATION,
                        COLUMN_CREATE_DATE,
                        COLUMN_EXPIRE_DATE,
                        COLUMN_ACTIVE)
                .build();

        this.dataHandler.createTable(this.tableBannedPlayers);
        this.dataHandler.createTable(this.tableBannedIPs);

        this.purgeOldEntries();

        this.dataHandler.addTableSync(this.tableBannedPlayers, this::syncPlayerPunishments);
        this.dataHandler.addTableSync(this.tableBannedIPs, this::syncInetPunishments);
    }

    private void syncPlayerPunishments(ResultSet resultSet) {
        try {
            PlayerPunishment punishment = BansQueries.PLAYER_PUNISHMENT_LOADER.map(resultSet);
            if (punishment == null)
                return;

            PunishmentType type = punishment.getType();
            PunishmentRepository repository = this.module.getPunishmentRepository(type);
            repository.removePlayerPunishment(punishment);
            repository.addPlayerPunishment(punishment);
        } catch (SQLException exception) {
            exception.printStackTrace();
        }
    }

    private void syncInetPunishments(ResultSet resultSet) {
        try {
            InetPunishment punishment = BansQueries.INET_PUNISHMENT_LOADER.map(resultSet);
            if (punishment == null)
                return;

            PunishmentType type = punishment.getType();
            PunishmentRepository repository = this.module.getPunishmentRepository(type);
            repository.removeInetPunishment(punishment);
            repository.addInetPunishment(punishment);
        } catch (SQLException exception) {
            exception.printStackTrace();
        }
    }

    public CompletableFuture<Void> purgeOldEntries() {
        LocalDateTime deadline = TimeUtil.getCurrentDateTime()
                .minusDays(this.dataHandler.getConfig().getPurgePeriod());
        long deadlineMs = TimeUtil.toEpochMillis(deadline);
        List<Table> tables = List.of(this.tableBannedIPs, this.tableBannedPlayers);

        return this.dataHandler.runDb(() -> {
            for (Table table : tables) {
                this.dataHandler.delete(table,
                        Wheres.where(COLUMN_EXPIRE_DATE, Operator.SMALLER, o -> deadlineMs)
                                .and(COLUMN_EXPIRE_DATE, Operator.GREATER, o -> 0));
            }
        });
    }

    public List<PlayerPunishment> getPlayerPunishments() {
        return this.dataHandler.selectAny(this.tableBannedPlayers, BansQueries.SELECT_PLAYER_PUNISHMENT);
    }

    public List<InetPunishment> getInetPunishments() {
        return this.dataHandler.selectAny(this.tableBannedIPs, BansQueries.SELECT_INET_PUNISHMENT);
    }

    public CompletableFuture<Void> insertPunishment(InetPunishment bannedIp) {
        return this.dataHandler.runDb(() -> this.dataHandler.insert(this.tableBannedIPs, BansQueries.INSERT_IP, bannedIp));
    }

    public CompletableFuture<Void> insertPunishment(PlayerPunishment bannedPlayer) {
        return this.dataHandler.runDb(
                () -> this.dataHandler.insert(this.tableBannedPlayers, BansQueries.INSERT_PLAYER, bannedPlayer));
    }

    public CompletableFuture<Void> updateInetPunishments(Collection<InetPunishment> punishments) {
        if (punishments.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> this.dataHandler.update(this.tableBannedIPs, BansQueries.UPDATE_IP, punishments,
                Wheres.whereUUID(COLUMN_BAN_ID, AbstractPunishment::getId)));
    }

    public CompletableFuture<Void> updatePlayerPunishments(Collection<PlayerPunishment> punishments) {
        if (punishments.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        return this.dataHandler.runDb(() -> this.dataHandler.update(this.tableBannedPlayers, BansQueries.UPDATE_PLAYER, punishments,
                Wheres.whereUUID(COLUMN_BAN_ID, AbstractPunishment::getId)));
    }

    public CompletableFuture<Void> deleteInetPunishment(InetPunishment inetPunishment) {
        return this.dataHandler.runDb(() -> this.dataHandler.delete(this.tableBannedIPs, inetPunishment,
                Wheres.whereUUID(COLUMN_BAN_ID, AbstractPunishment::getId)));
    }

    public CompletableFuture<Void> deletePlayerPunishment(PlayerPunishment playerPunishment) {
        return this.dataHandler.runDb(() -> this.dataHandler.delete(this.tableBannedPlayers, playerPunishment,
                Wheres.whereUUID(COLUMN_BAN_ID, AbstractPunishment::getId)));
    }
}

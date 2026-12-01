package su.nightexpress.sunlight.moduleImpl.economy.data;

import su.nightexpress.nightcore.db.column.Column;

import java.util.UUID;

public class EconomyColumns {

    // Currencies
    public static final Column<String> CURRENCY_ID = Column.stringType("currencyId", 64).primaryKey().build();
    public static final Column<String> CURRENCY_NAME = Column.stringType("name", 64).build();
    public static final Column<String> CURRENCY_NAME_PLURAL = Column.stringType("namePlural", 64).build();
    public static final Column<String> CURRENCY_SYMBOL = Column.stringType("symbol", 16).build();
    public static final Column<String> CURRENCY_FORMAT = Column.stringType("format", 64).build();
    public static final Column<Boolean> CURRENCY_DECIMALS = Column.booleanType("decimals").defaultValue(false).build();
    public static final Column<Boolean> CURRENCY_PRIMARY = Column.booleanType("isPrimary").defaultValue(false).build();
    public static final Column<Boolean> CURRENCY_ENABLED = Column.booleanType("enabled").defaultValue(true).build();
    public static final Column<Boolean> CURRENCY_EXCHANGE = Column.booleanType("exchangeAllowed").defaultValue(true).build();
    public static final Column<Boolean> CURRENCY_LEADERBOARD = Column.booleanType("leaderboardEnabled").defaultValue(true).build();
    public static final Column<Double> CURRENCY_START = Column.doubleType("startBalance").defaultValue(0D).build();
    public static final Column<Double> CURRENCY_MIN = Column.doubleType("minBalance").defaultValue(0D).build();
    public static final Column<Double> CURRENCY_MAX = Column.doubleType("maxBalance").defaultValue(1_000_000_000D).build();
    public static final Column<String> CURRENCY_META = Column.mediumText("meta").defaultValue("{}").build();

    // Accounts
    public static final Column<UUID> ACCOUNT_ID = Column.uuidType("playerId").primaryKey().build();
    public static final Column<String> ACCOUNT_NAME = Column.stringType("name", 32).build();
    public static final Column<Boolean> ACCOUNT_PAY = Column.booleanType("payEnabled").defaultValue(true).build();
    public static final Column<Boolean> ACCOUNT_BALTOP_HIDDEN = Column.booleanType("baltopHidden").defaultValue(false).build();
    public static final Column<String> ACCOUNT_BALANCES = Column.mediumText("balances").defaultValue("{}").build();
    public static final Column<String> ACCOUNT_META = Column.mediumText("meta").defaultValue("{}").build();

    // Banks
    public static final Column<String> BANK_ID = Column.stringType("bankId", 64).primaryKey().build();
    public static final Column<String> BANK_NAME = Column.stringType("name", 64).build();
    public static final Column<UUID> BANK_OWNER = Column.uuidType("ownerId").build();
    public static final Column<String> BANK_MEMBERS = Column.mediumText("members").defaultValue("{}").build();
    public static final Column<String> BANK_BALANCES = Column.mediumText("balances").defaultValue("{}").build();
    public static final Column<String> BANK_META = Column.mediumText("meta").defaultValue("{}").build();

    // Transactions
    public static final Column<String> TX_ID = Column.stringType("txId", 32).primaryKey().build();
    public static final Column<Long> TX_TIME = Column.longType("timestamp").defaultValue(0L).build();
    public static final Column<String> TX_SERVER = Column.stringType("serverId", 64).build();
    public static final Column<String> TX_TYPE = Column.stringType("type", 32).build();
    public static final Column<String> TX_ACTOR_ID = Column.stringType("actorId", 64).build();
    public static final Column<String> TX_ACTOR_NAME = Column.stringType("actorName", 32).build();
    public static final Column<String> TX_SOURCE = Column.stringType("sourceId", 64).build();
    public static final Column<String> TX_TARGET = Column.stringType("targetId", 64).build();
    public static final Column<String> TX_CURRENCY = Column.stringType("currencyId", 64).build();
    public static final Column<Double> TX_GROSS = Column.doubleType("gross").defaultValue(0D).build();
    public static final Column<Double> TX_FEE = Column.doubleType("fee").defaultValue(0D).build();
    public static final Column<Double> TX_TAX = Column.doubleType("tax").defaultValue(0D).build();
    public static final Column<Double> TX_NET = Column.doubleType("net").defaultValue(0D).build();
    public static final Column<String> TX_STATUS = Column.stringType("status", 32).build();
    public static final Column<String> TX_REASON = Column.mediumText("reason").build();

    private EconomyColumns() {}
}

package su.nightexpress.sunlight.moduleImpl.economy.data;

import java.math.BigDecimal;
import su.nightexpress.nightcore.db.column.Column;

import java.util.UUID;

public class EconomyColumns {

    // Currencies
    public static final Column<String> CURRENCY_ID = Column.stringType("currencyId", 64).primaryKey().build();
    public static final Column<String> CURRENCY_DATA = Column.mediumText("data").defaultValue("{}").build();

    // Accounts
    public static final Column<UUID> ACCOUNT_ID = Column.uuidType("playerId").primaryKey().build();
    public static final Column<String> ACCOUNT_DATA = Column.mediumText("data").defaultValue("{}").build();

    // Banks
    public static final Column<String> BANK_ID = Column.stringType("bankId", 64).primaryKey().build();
    public static final Column<String> BANK_DATA = Column.mediumText("data").defaultValue("{}").build();

    // Transactions
    public static final Column<String> TX_ID = Column.stringType("txId", 36).primaryKey().build();
    public static final Column<Long> TX_TIME = Column.longType("timestamp").defaultValue(0L).build();
    public static final Column<String> TX_SERVER = Column.stringType("serverId", 64).build();
    public static final Column<String> TX_TYPE = Column.stringType("type", 32).build();
    public static final Column<String> TX_SOURCE_ID = Column.stringType("sourceId", 64).build();
    public static final Column<String> TX_SOURCE_NAME = Column.stringType("sourceName", 64).build();
    public static final Column<String> TX_TARGET_ID = Column.stringType("targetId", 64).build();
    public static final Column<String> TX_TARGET_NAME = Column.stringType("targetName", 64).build();
    public static final Column<String> TX_CURRENCY = Column.stringType("currencyId", 64).build();
    public static final Column<Double> TX_GROSS = Column.doubleType("gross").defaultValue(0D).build();
    public static final Column<Double> TX_FEE = Column.doubleType("fee").defaultValue(0D).build();
    public static final Column<Double> TX_TAX = Column.doubleType("tax").defaultValue(0D).build();
    public static final Column<Double> TX_NET = Column.doubleType("net").defaultValue(0D).build();
    public static final Column<String> TX_STATUS = Column.stringType("status", 32).build();
    public static final Column<String> TX_REASON = Column.mediumText("reason").build();

    private EconomyColumns() {
    }
}

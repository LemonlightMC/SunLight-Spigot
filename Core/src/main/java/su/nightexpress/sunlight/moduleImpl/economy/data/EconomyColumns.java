package su.nightexpress.sunlight.moduleImpl.economy.data;

import su.nightexpress.nightcore.db.column.Column;

import java.util.UUID;

public final class EconomyColumns {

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
    public static final Column<String> TX_SERVER = Column.stringType("server", 64).defaultValue("").build();
    public static final Column<String> TX_TYPE = Column.stringType("type", 32).defaultValue("OTHER").build();
    public static final Column<String> TX_CURRENCY = Column.stringType("currencyId", 64).defaultValue("").build();
    public static final Column<String> TX_FROM_ID = Column.stringType("fromId", 36).build();
    public static final Column<String> TX_FROM_NAME = Column.stringType("fromName", 64).defaultValue("").build();
    public static final Column<String> TX_TO_ID = Column.stringType("toId", 36).build();
    public static final Column<String> TX_TO_NAME = Column.stringType("toName", 64).defaultValue("").build();
    public static final Column<String> TX_GROSS = Column.stringType("gross", 64).defaultValue("0").build();
    public static final Column<String> TX_FEE = Column.stringType("fee", 64).defaultValue("0").build();
    public static final Column<String> TX_TAX = Column.stringType("tax", 64).defaultValue("0").build();
    public static final Column<String> TX_NET = Column.stringType("net", 64).defaultValue("0").build();
    public static final Column<String> TX_NOTE = Column.mediumText("note").defaultValue("").build();

    private EconomyColumns() {
    }
}

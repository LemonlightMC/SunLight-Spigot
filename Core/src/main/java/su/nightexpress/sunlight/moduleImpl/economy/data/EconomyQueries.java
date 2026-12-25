package su.nightexpress.sunlight.moduleImpl.economy.data;

import su.nightexpress.nightcore.db.statement.RowMapper;
import su.nightexpress.nightcore.db.statement.template.InsertStatement;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.PlayerAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static su.nightexpress.sunlight.moduleImpl.economy.data.EconomyColumns.*;

public class EconomyQueries {

    private static <T> T fromJson(final String json, final Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return DataHandler.GSON.fromJson(json, type);
        } catch (final Exception e) {
            try {
                if (org.bukkit.Bukkit.getLogger() != null) {
                    org.bukkit.Bukkit.getLogger().warning(
                            "[Economy] Failed to parse stored " + type.getSimpleName() + " row: " + e.getMessage());
                }
            } catch (final Exception ignored) {
            }
            return null;
        }
    }

    public static final RowMapper<Currency> CURRENCY_LOADER = rs -> {
        try {
            final Currency currency = fromJson(rs.getString(CURRENCY_DATA.getName()), Currency.class);
            return currency == null || currency.id() == null || currency.id().isBlank() ? null : currency;
        } catch (final Exception e) {
            return null;
        }
    };

    public static final InsertStatement<Currency> INSERT_CURRENCY = InsertStatement.builder(Currency.class)
            .setString(CURRENCY_ID, Currency::id)
            .setString(CURRENCY_DATA, c -> DataHandler.GSON.toJson(c))
            .updateOnConflict()
            .build();

    public static final SelectStatement<Currency> SELECT_CURRENCY = SelectStatement.builder(CURRENCY_LOADER).build();

    public static final RowMapper<PlayerAccount> ACCOUNT_LOADER = rs -> {
        try {
            final PlayerAccount account = fromJson(rs.getString(ACCOUNT_DATA.getName()), PlayerAccount.class);
            if (account == null || account.id() == null) {
                return null;
            }
            account.pruneOldDaily();
            account.markClean();
            return account;
        } catch (final Exception e) {
            return null;
        }
    };

    public static final InsertStatement<PlayerAccount> INSERT_ACCOUNT = InsertStatement.builder(PlayerAccount.class)
            .setUUID(ACCOUNT_ID, PlayerAccount::id)
            .setString(ACCOUNT_DATA, a -> DataHandler.GSON.toJson(a))
            .updateOnConflict()
            .build();

    public static final SelectStatement<PlayerAccount> SELECT_ACCOUNT = SelectStatement.builder(ACCOUNT_LOADER)
            .build();

    public static final RowMapper<BankAccount> BANK_LOADER = rs -> {
        try {
            final BankAccount bank = fromJson(rs.getString(BANK_DATA.getName()), BankAccount.class);
            if (bank == null) {
                return null;
            }
            bank.pruneExpired();
            bank.markClean();
            return bank;
        } catch (final Exception e) {
            return null;
        }
    };

    public static final InsertStatement<BankAccount> INSERT_BANK = InsertStatement.builder(BankAccount.class)
            .setString(BANK_ID, b -> b.id().toString())
            .setString(BANK_DATA, b -> DataHandler.GSON.toJson(b))
            .updateOnConflict()
            .build();

    public static final SelectStatement<BankAccount> SELECT_BANK = SelectStatement.builder(BANK_LOADER).build();

    public static final RowMapper<TransactionRecord> TX_LOADER = rs -> {
        try {
            final UUID id = rs.getObject(TX_ID.getName(), UUID.class);
            if (id == null) {
                return null;
            }
            TransactionType type;
            try {
                type = TransactionType.valueOf(rs.getString(TX_TYPE.getName()));
            } catch (final Exception e) {
                type = TransactionType.OTHER;
            }
            return new TransactionRecord(id,
                    Instant.ofEpochMilli(rs.getLong(TX_TIME.getName())),
                    rs.getString(TX_SERVER.getName()),
                    type,
                    rs.getObject(TX_SOURCE_ID.getName(), UUID.class),
                    rs.getString(TX_SOURCE_NAME.getName()),
                    rs.getObject(TX_TARGET_ID.getName(), UUID.class),
                    rs.getString(TX_TARGET_NAME.getName()),
                    rs.getString(TX_CURRENCY.getName()),
                    BigDecimal.valueOf(rs.getDouble(TX_GROSS.getName())),
                    BigDecimal.valueOf(rs.getDouble(TX_FEE.getName())),
                    BigDecimal.valueOf(rs.getDouble(TX_TAX.getName())),
                    BigDecimal.valueOf(rs.getDouble(TX_NET.getName())),
                    rs.getBoolean(TX_STATUS.getName()),
                    rs.getString(TX_REASON.getName()));
        } catch (final Exception e) {
            return null;
        }
    };

    public static final InsertStatement<TransactionRecord> INSERT_TX = InsertStatement.builder(TransactionRecord.class)
            .setString(TX_ID, r -> r.id().toString())
            .setLong(TX_TIME, record -> record.timestamp().toEpochMilli())
            .setString(TX_SERVER, TransactionRecord::serverId)
            .setString(TX_TYPE, r -> r.type().name())
            .setString(TX_SOURCE_ID, r -> r.sourceId() == null ? null : r.sourceId().toString())
            .setString(TX_SOURCE_NAME, TransactionRecord::sourceName)
            .setString(TX_TARGET_ID, r -> r.targetId() == null ? null : r.targetId().toString())
            .setString(TX_TARGET_NAME, TransactionRecord::targetName)
            .setString(TX_CURRENCY, TransactionRecord::currencyId)
            .setDouble(TX_GROSS, r -> r.gross() == null ? 0D : r.gross().doubleValue())
            .setDouble(TX_FEE, r -> r.fee() == null ? 0D : r.fee().doubleValue())
            .setDouble(TX_TAX, r -> r.tax() == null ? 0D : r.tax().doubleValue())
            .setDouble(TX_NET, r -> r.net() == null ? 0D : r.net().doubleValue())
            .setBoolean(TX_STATUS, TransactionRecord::success)
            .setString(TX_REASON, TransactionRecord::reason)
            .updateOnConflict()
            .build();

    public static final SelectStatement<TransactionRecord> SELECT_TX = SelectStatement.builder(TX_LOADER).build();
}

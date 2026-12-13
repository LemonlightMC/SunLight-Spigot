package su.nightexpress.sunlight.moduleImpl.economy.data;

import su.nightexpress.nightcore.db.statement.RowMapper;
import su.nightexpress.nightcore.db.statement.template.InsertStatement;
import su.nightexpress.nightcore.db.statement.template.SelectStatement;
import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.economy.impl.BankAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.Currency;
import su.nightexpress.sunlight.moduleImpl.economy.impl.EconomyAccount;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionRecord;
import su.nightexpress.sunlight.moduleImpl.economy.impl.TransactionType;

import java.time.Instant;

import static su.nightexpress.sunlight.moduleImpl.economy.data.EconomyColumns.*;

public class EconomyQueries {

    private static <T> T fromJson(final String json, final Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return DataHandler.GSON.fromJson(json, type);
        } catch (final Exception ignored) {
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

    public static final RowMapper<EconomyAccount> ACCOUNT_LOADER = rs -> {
        try {
            final EconomyAccount account = fromJson(rs.getString(ACCOUNT_DATA.getName()), EconomyAccount.class);
            if (account == null || account.ownerId() == null) {
                return null;
            }
            account.pruneOldDaily();
            account.markClean();
            return account;
        } catch (final Exception e) {
            return null;
        }
    };

    public static final InsertStatement<EconomyAccount> INSERT_ACCOUNT = InsertStatement.builder(EconomyAccount.class)
            .setUUID(ACCOUNT_ID, EconomyAccount::ownerId)
            .setString(ACCOUNT_DATA, a -> DataHandler.GSON.toJson(a))
            .updateOnConflict()
            .build();

    public static final SelectStatement<EconomyAccount> SELECT_ACCOUNT = SelectStatement.builder(ACCOUNT_LOADER)
            .build();

    public static final RowMapper<BankAccount> BANK_LOADER = rs -> {
        try {
            final BankAccount bank = fromJson(rs.getString(BANK_DATA.getName()), BankAccount.class);
            if (bank == null || bank.id() == null || bank.id().isBlank()) {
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
            .setString(BANK_ID, BankAccount::id)
            .setString(BANK_DATA, b -> DataHandler.GSON.toJson(b))
            .updateOnConflict()
            .build();

    public static final SelectStatement<BankAccount> SELECT_BANK = SelectStatement.builder(BANK_LOADER).build();

    public static final RowMapper<TransactionRecord> TX_LOADER = rs -> {
        try {
            final String id = rs.getString(TX_ID.getName());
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
                    rs.getString(TX_ACTOR_ID.getName()),
                    rs.getString(TX_ACTOR_NAME.getName()),
                    rs.getString(TX_SOURCE.getName()),
                    rs.getString(TX_TARGET.getName()),
                    rs.getString(TX_CURRENCY.getName()),
                    rs.getDouble(TX_GROSS.getName()),
                    rs.getDouble(TX_FEE.getName()),
                    rs.getDouble(TX_TAX.getName()),
                    rs.getDouble(TX_NET.getName()),
                    rs.getString(TX_STATUS.getName()),
                    rs.getString(TX_REASON.getName()));
        } catch (final Exception e) {
            return null;
        }
    };

    public static final InsertStatement<TransactionRecord> INSERT_TX = InsertStatement.builder(TransactionRecord.class)
            .setString(TX_ID, TransactionRecord::id)
            .setLong(TX_TIME, record -> record.timestamp().toEpochMilli())
            .setString(TX_SERVER, TransactionRecord::serverId)
            .setString(TX_TYPE, r -> r.type().name())
            .setString(TX_ACTOR_ID, TransactionRecord::actorId)
            .setString(TX_ACTOR_NAME, TransactionRecord::actorName)
            .setString(TX_SOURCE, TransactionRecord::sourceId)
            .setString(TX_TARGET, TransactionRecord::targetId)
            .setString(TX_CURRENCY, TransactionRecord::currencyId)
            .setDouble(TX_GROSS, TransactionRecord::gross)
            .setDouble(TX_FEE, TransactionRecord::fee)
            .setDouble(TX_TAX, TransactionRecord::tax)
            .setDouble(TX_NET, TransactionRecord::net)
            .setString(TX_STATUS, TransactionRecord::status)
            .setString(TX_REASON, TransactionRecord::reason)
            .updateOnConflict()
            .build();

    public static final SelectStatement<TransactionRecord> SELECT_TX = SelectStatement.builder(TX_LOADER).build();
}

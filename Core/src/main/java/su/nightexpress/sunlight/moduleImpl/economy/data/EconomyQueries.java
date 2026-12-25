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

public final class EconomyQueries {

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
            final UUID id = parseUuid(rs.getString(TX_ID.getName()));
            if (id == null) {
                return null;
            }

            final long ts = rs.getLong(TX_TIME.getName());
            final Instant timestamp = ts > 0L ? Instant.ofEpochMilli(ts) : Instant.EPOCH;
            final TransactionType type = parseType(rs.getString(TX_TYPE.getName()));

            return new TransactionRecord(
                    id,
                    timestamp,
                    safe(rs.getString(TX_SERVER.getName())),
                    type,
                    safe(rs.getString(TX_CURRENCY.getName())),
                    parseUuid(rs.getString(TX_FROM_ID.getName())),
                    safe(rs.getString(TX_FROM_NAME.getName())),
                    parseUuid(rs.getString(TX_TO_ID.getName())),
                    safe(rs.getString(TX_TO_NAME.getName())),
                    parseDecimal(rs.getString(TX_GROSS.getName())),
                    parseDecimal(rs.getString(TX_FEE.getName())),
                    parseDecimal(rs.getString(TX_TAX.getName())),
                    parseDecimal(rs.getString(TX_NET.getName())),
                    safe(rs.getString(TX_NOTE.getName()))
            );
        } catch (final Exception e) {
            return null;
        }
    };

    public static final InsertStatement<TransactionRecord> INSERT_TX = InsertStatement.builder(TransactionRecord.class)
            .setString(TX_ID, r -> r.id().toString())
            .setLong(TX_TIME, r -> r.timestamp() == null ? 0L : r.timestamp().toEpochMilli())
            .setString(TX_SERVER, TransactionRecord::server)
            .setString(TX_TYPE, r -> r.type() == null ? TransactionType.OTHER.name() : r.type().name())
            .setString(TX_CURRENCY, TransactionRecord::currencyId)
            .setString(TX_FROM_ID, r -> r.fromId() == null ? null : r.fromId().toString())
            .setString(TX_FROM_NAME, TransactionRecord::fromName)
            .setString(TX_TO_ID, r -> r.toId() == null ? null : r.toId().toString())
            .setString(TX_TO_NAME, TransactionRecord::toName)
            .setString(TX_GROSS, r -> toDecimalString(r.gross()))
            .setString(TX_FEE, r -> toDecimalString(r.fee()))
            .setString(TX_TAX, r -> toDecimalString(r.tax()))
            .setString(TX_NET, r -> toDecimalString(r.net()))
            .setString(TX_NOTE, TransactionRecord::note)
            .updateOnConflict()
            .build();

    public static final SelectStatement<TransactionRecord> SELECT_TX = SelectStatement.builder(TX_LOADER).build();

    private static UUID parseUuid(final String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (final Exception ignored) {
            return null;
        }
    }

    private static TransactionType parseType(final String raw) {
        if (raw == null || raw.isBlank()) {
            return TransactionType.OTHER;
        }
        try {
            return TransactionType.valueOf(raw);
        } catch (final Exception ignored) {
            return TransactionType.OTHER;
        }
    }

    private static BigDecimal parseDecimal(final String raw) {
        if (raw == null || raw.isBlank()) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(raw);
        } catch (final Exception ignored) {
            return BigDecimal.ZERO;
        }
    }

    private static String toDecimalString(final BigDecimal value) {
        final BigDecimal safe = value == null ? BigDecimal.ZERO : value;
        final BigDecimal stripped = safe.stripTrailingZeros();
        if (stripped.scale() < 0) {
            return stripped.setScale(0).toPlainString();
        }
        return stripped.toPlainString();
    }

    private static String safe(final String value) {
        return value == null ? "" : value;
    }

    private EconomyQueries() {
    }
}

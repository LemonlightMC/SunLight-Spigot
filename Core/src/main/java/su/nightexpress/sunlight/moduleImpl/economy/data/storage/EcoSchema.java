package su.nightexpress.sunlight.moduleImpl.economy.data.storage;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class EcoSchema {

    private EcoSchema() {
    }

    public static void init(final EcoDatabase db) throws SQLException {
        try (Connection c = db.connection(); Statement st = c.createStatement()) {
            // Currencies (small, JSON payload is fine for nested icon/settings).
            st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_currencies (" +
                    "currency_id VARCHAR(64) PRIMARY KEY," +
                    "payload TEXT NOT NULL," +
                    "updated_at BIGINT NOT NULL DEFAULT 0," +
                    "version BIGINT NOT NULL DEFAULT 0" +
                    ")");

            // Accounts (core row) + normalized balances.
            st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_accounts (" +
                    "player_id VARCHAR(36) PRIMARY KEY," +
                    "name VARCHAR(64) NOT NULL DEFAULT ''," +
                    "payload TEXT NOT NULL," +
                    "updated_at BIGINT NOT NULL DEFAULT 0," +
                    "version BIGINT NOT NULL DEFAULT 0" +
                    ")");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_account_balances (" +
                    "account_id VARCHAR(36) NOT NULL," +
                    "currency_id VARCHAR(64) NOT NULL," +
                    "amount NUMERIC(32,8) NOT NULL DEFAULT 0," +
                    "PRIMARY KEY(account_id, currency_id)" +
                    ")");

            // Banks + normalized balances.
            st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_banks (" +
                    "bank_id VARCHAR(36) PRIMARY KEY," +
                    "owner_id VARCHAR(36) NOT NULL DEFAULT ''," +
                    "name VARCHAR(64) NOT NULL DEFAULT ''," +
                    "type VARCHAR(32) NOT NULL DEFAULT 'PERSONAL'," +
                    "payload TEXT NOT NULL," +
                    "updated_at BIGINT NOT NULL DEFAULT 0," +
                    "version BIGINT NOT NULL DEFAULT 0" +
                    ")");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_bank_balances (" +
                    "bank_id VARCHAR(36) NOT NULL," +
                    "currency_id VARCHAR(64) NOT NULL," +
                    "amount NUMERIC(32,8) NOT NULL DEFAULT 0," +
                    "PRIMARY KEY(bank_id, currency_id)" +
                    ")");

            // Transactions (append-only ledger).
            st.executeUpdate("CREATE TABLE IF NOT EXISTS eco_transactions (" +
                    "tx_id VARCHAR(36) PRIMARY KEY," +
                    "ts BIGINT NOT NULL," +
                    "server VARCHAR(64) NOT NULL DEFAULT ''," +
                    "type VARCHAR(32) NOT NULL DEFAULT 'OTHER'," +
                    "currency_id VARCHAR(64) NOT NULL DEFAULT ''," +
                    "from_id VARCHAR(36)," +
                    "from_name VARCHAR(64) NOT NULL DEFAULT ''," +
                    "to_id VARCHAR(36)," +
                    "to_name VARCHAR(64) NOT NULL DEFAULT ''," +
                    "gross NUMERIC(32,8) NOT NULL DEFAULT 0," +
                    "fee NUMERIC(32,8) NOT NULL DEFAULT 0," +
                    "tax NUMERIC(32,8) NOT NULL DEFAULT 0," +
                    "net NUMERIC(32,8) NOT NULL DEFAULT 0," +
                    "note TEXT NOT NULL" +
                    ")");

            // Indexes (safe to attempt; ignore "already exists" failures).
            createIndex(st, "CREATE INDEX idx_eco_tx_from_ts ON eco_transactions(from_id, ts)");
            createIndex(st, "CREATE INDEX idx_eco_tx_to_ts ON eco_transactions(to_id, ts)");
            createIndex(st, "CREATE INDEX idx_eco_tx_ts ON eco_transactions(ts)");
            createIndex(st, "CREATE INDEX idx_eco_tx_currency_ts ON eco_transactions(currency_id, ts)");
            createIndex(st, "CREATE INDEX idx_eco_acc_bal_currency ON eco_account_balances(currency_id, amount)");
            createIndex(st, "CREATE INDEX idx_eco_bank_owner ON eco_banks(owner_id)");
            createIndex(st, "CREATE INDEX idx_eco_accounts_name ON eco_accounts(name)");
        }
    }

    private static void createIndex(final Statement st, final String sql) {
        try {
            st.executeUpdate(sql);
        } catch (final SQLException ignored) {
            // Index already exists (or DB doesn't support IF NOT EXISTS for indexes in this form) - safe to ignore.
        }
    }
}

package su.nightexpress.sunlight.moduleImpl.economy.data.storage;

import su.nightexpress.sunlight.data.DataHandler;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class EcoDatabase {

    @FunctionalInterface
    public interface SqlFunction<T, R> {
        R apply(T value) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlConsumer<T> {
        void accept(T value) throws SQLException;
    }

    public enum Dialect {
        SQLITE,
        MYSQL,
        POSTGRES
    }

    private final EconomyModule module;
    private final DataHandler dataHandler;
    private final Dialect dialect;

    public EcoDatabase(final EconomyModule module, final DataHandler dataHandler) {
        this.module = module;
        this.dataHandler = dataHandler;
        this.dialect = this.detectDialect();
    }

    private Dialect detectDialect() {
        try (Connection connection = this.dataHandler.getConnection()) {
            final String url = connection.getMetaData().getURL();
            return dialectFromUrl(url);
        } catch (final Exception e) {
            this.module.warn("Failed to detect global database dialect, defaulting to SQLITE: " + e.getMessage());
            return Dialect.SQLITE;
        }
    }

    private static Dialect dialectFromUrl(String url) {
        if (url == null)
            return Dialect.SQLITE;
        final String lower = url.toLowerCase();
        if (lower.startsWith("jdbc:mysql:") || lower.startsWith("jdbc:mariadb:")) {
            return Dialect.MYSQL;
        }
        if (lower.startsWith("jdbc:postgresql:")) {
            return Dialect.POSTGRES;
        }
        return Dialect.SQLITE;
    }

    public Dialect dialect() {
        return this.dialect;
    }

    public boolean isMySql() {
        return this.dialect == Dialect.MYSQL;
    }

    public boolean isPostgres() {
        return this.dialect == Dialect.POSTGRES;
    }

    public EconomyModule module() {
        return this.module;
    }

    public Connection connection() throws SQLException {
        final Connection connection = this.dataHandler.getConnection();
        if (this.dialect == Dialect.SQLITE) {
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys=ON");
                st.execute("PRAGMA busy_timeout=5000");
            }
        }
        return connection;
    }

    public <T> CompletableFuture<T> supplyAsync(final SqlFunction<Connection, T> work) {
        return this.dataHandler.supplyDb(() -> {
            try (Connection c = this.connection()) {
                return work.apply(c);
            }
        });
    }

    public CompletableFuture<Void> runAsync(final SqlConsumer<Connection> work) {
        return this.dataHandler.runDb(() -> {
            try (Connection c = this.connection()) {
                work.accept(c);
            }
        });
    }

    /** Sync boundary (init/load paths). */
    public <T> T call(final SqlFunction<Connection, T> work) {
        try (Connection c = this.connection()) {
            return work.apply(c);
        } catch (final SQLException e) {
            throw new RuntimeException(e);
        }
    }

    /** Sync boundary (init/load paths). */
    public void run(final SqlConsumer<Connection> work) {
        try (Connection c = this.connection()) {
            work.accept(c);
        } catch (final SQLException e) {
            throw new RuntimeException(e);
        }
    }



    public <T> T inTransaction(final SqlFunction<Connection, T> work) {
        try (Connection c = this.connection()) {
            final boolean old = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                final T result = work.apply(c);
                c.commit();
                return result;
            } catch (final Exception e) {
                try {
                    c.rollback();
                } catch (final SQLException ignored) {
                }
                if (e instanceof SQLException se) {
                    throw new RuntimeException(se);
                }
                throw new RuntimeException(e);
            } finally {
                try {
                    c.setAutoCommit(old);
                } catch (final SQLException ignored) {
                }
            }
        } catch (final SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void inTransactionVoid(final SqlConsumer<Connection> work) {
        this.inTransaction(c -> {
            work.accept(c);
            return null;
        });
    }

    public int executeUpdate(final Connection c, final String sql, final SqlConsumer<PreparedStatement> binder)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            binder.accept(ps);
            return ps.executeUpdate();
        }
    }

    public <T> List<T> queryList(final Connection c, final String sql, final SqlConsumer<PreparedStatement> binder,
            final SqlFunction<ResultSet, T> mapper) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (binder != null) {
                binder.accept(ps);
            }
            try (ResultSet rs = ps.executeQuery()) {
                final List<T> out = new ArrayList<>();
                while (rs.next()) {
                    final T value = mapper.apply(rs);
                    if (value != null) {
                        out.add(value);
                    }
                }
                return out;
            }
        }
    }

    public <T> T queryOne(final Connection c, final String sql, final SqlConsumer<PreparedStatement> binder,
            final SqlFunction<ResultSet, T> mapper) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (binder != null) {
                binder.accept(ps);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return mapper.apply(rs);
            }
        }
    }

    public void shutdown() {
        // Connection lifecycle and async execution are owned by the global DataHandler.
    }
}

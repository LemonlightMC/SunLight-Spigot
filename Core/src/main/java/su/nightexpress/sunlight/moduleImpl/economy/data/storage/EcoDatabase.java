package su.nightexpress.sunlight.moduleImpl.economy.data.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import su.nightexpress.sunlight.moduleImpl.economy.EconomyModule;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class EcoDatabase {

    public enum Dialect {
        SQLITE,
        MYSQL,
        POSTGRES
    }

    @FunctionalInterface
    public interface SqlFunction<T, R> {
        R apply(T value) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlConsumer<T> {
        void accept(T value) throws SQLException;
    }

    private final EconomyModule module;
    private final HikariDataSource dataSource;
    private final Dialect dialect;
    private final ExecutorService executor;

    public EcoDatabase(final EconomyModule module, final EcoDbSettings settings) {
        this.module = module;
        this.dialect = settings.dialect();
        this.executor = Executors.newSingleThreadExecutor(r -> {
            final Thread t = new Thread(r, "SunLight-Economy-DB");
            t.setDaemon(true);
            return t;
        });

        final HikariConfig config = new HikariConfig();
        config.setPoolName("SunLight-Economy");

        if (this.dialect == Dialect.MYSQL) {
            config.setJdbcUrl("jdbc:mysql://" + settings.host() + ":" + settings.port() + "/" + settings.database()
                    + "?useUnicode=true&characterEncoding=utf8&useSSL=" + settings.ssl()
                    + "&allowPublicKeyRetrieval=true&rewriteBatchedStatements=true");
            config.setUsername(settings.username());
            config.setPassword(settings.password());
            config.setMaximumPoolSize(Math.max(2, settings.poolSize()));
            config.setMinimumIdle(Math.min(2, config.getMaximumPoolSize()));
        }
        else if (this.dialect == Dialect.POSTGRES) {
            config.setJdbcUrl("jdbc:postgresql://" + settings.host() + ":" + settings.port() + "/" + settings.database()
                    + "?sslmode=" + (settings.ssl() ? "require" : "disable")
                    + "&reWriteBatchedInserts=true");
            config.setUsername(settings.username());
            config.setPassword(settings.password());
            config.setMaximumPoolSize(Math.max(2, settings.poolSize()));
            config.setMinimumIdle(Math.min(2, config.getMaximumPoolSize()));
        }
        else {
            final File file = new File(module.plugin().getDataFolder(), "modules/economy/" + settings.sqliteFile());
            final File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            }
            config.setJdbcUrl("jdbc:sqlite:" + file.getAbsolutePath());
            config.setMaximumPoolSize(1); // sqlite single-writer
            config.setMinimumIdle(1);
            config.addDataSourceProperty("journal_mode", "WAL");
            config.addDataSourceProperty("synchronous", "NORMAL");
            config.addDataSourceProperty("busy_timeout", "5000");
        }

        config.setConnectionTimeout(10_000L);
        config.setValidationTimeout(5_000L);
        config.setIdleTimeout(600_000L);
        config.setMaxLifetime(1_800_000L);

        this.dataSource = new HikariDataSource(config);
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
        final Connection connection = this.dataSource.getConnection();
        if (this.dialect == Dialect.SQLITE) {
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys=ON");
                st.execute("PRAGMA busy_timeout=5000");
            }
        }
        return connection;
    }

    public <T> CompletableFuture<T> supplyAsync(final SqlFunction<Connection, T> work) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection c = this.connection()) {
                return work.apply(c);
            } catch (final Exception e) {
                throw new RuntimeException(e);
            }
        }, this.executor);
    }

    public CompletableFuture<Void> runAsync(final SqlConsumer<Connection> work) {
        return CompletableFuture.runAsync(() -> {
            try (Connection c = this.connection()) {
                work.accept(c);
            } catch (final Exception e) {
                throw new RuntimeException(e);
            }
        }, this.executor);
    }

    public <T> T call(final SqlFunction<Connection, T> work) {
        try (Connection c = this.connection()) {
            return work.apply(c);
        } catch (final SQLException e) {
            throw new RuntimeException(e);
        }
    }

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

    public int executeUpdate(final Connection c, final String sql, final SqlConsumer<PreparedStatement> binder) throws SQLException {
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
        this.executor.shutdown();
        try {
            if (!this.executor.awaitTermination(10, TimeUnit.SECONDS)) {
                this.executor.shutdownNow();
            }
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            this.executor.shutdownNow();
        }
        try {
            this.dataSource.close();
        } catch (final Exception ignored) {
        }
    }
}

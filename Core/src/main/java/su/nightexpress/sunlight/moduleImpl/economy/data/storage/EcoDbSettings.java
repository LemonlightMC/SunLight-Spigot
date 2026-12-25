package su.nightexpress.sunlight.moduleImpl.economy.data.storage;

import su.nightexpress.sunlight.moduleImpl.economy.config.EconomySettings;

public record EcoDbSettings(
        EcoDatabase.Dialect dialect,
        String sqliteFile,
        String host,
        int port,
        String database,
        String username,
        String password,
        boolean ssl,
        int poolSize
) {

    public static EcoDbSettings from(final EconomySettings settings) {
        final String raw = settings.dbType() == null ? "SQLITE" : settings.dbType().trim().toUpperCase();
        final EcoDatabase.Dialect dialect = switch (raw) {
            case "MYSQL", "MARIADB" -> EcoDatabase.Dialect.MYSQL;
            case "POSTGRES", "POSTGRESQL" -> EcoDatabase.Dialect.POSTGRES;
            default -> EcoDatabase.Dialect.SQLITE;
        };

        final boolean postgres = dialect == EcoDatabase.Dialect.POSTGRES;
        final String host = postgres ? settings.pgHost() : settings.dbHost();
        final int port = postgres ? settings.pgPort() : settings.dbPort();
        final String database = postgres ? settings.pgDatabase() : settings.dbDatabase();
        final String username = postgres ? settings.pgUsername() : settings.dbUsername();
        final String password = postgres ? settings.pgPassword() : settings.dbPassword();
        final boolean ssl = postgres ? settings.pgSsl() : settings.dbSsl();
        final int poolSize = postgres ? settings.pgPoolSize() : settings.dbPoolSize();

        return new EcoDbSettings(
                dialect,
                settings.dbSqliteFile() == null || settings.dbSqliteFile().isBlank() ? "economy.db" : settings.dbSqliteFile().trim(),
                host == null ? "127.0.0.1" : host.trim(),
                port,
                database == null ? "sunlight" : database.trim(),
                username == null ? "" : username,
                password == null ? "" : password,
                ssl,
                Math.max(2, poolSize)
        );
    }
}

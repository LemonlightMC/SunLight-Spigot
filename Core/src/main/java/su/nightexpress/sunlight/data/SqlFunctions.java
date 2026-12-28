package su.nightexpress.sunlight.data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

public class SqlFunctions {
    @FunctionalInterface
    public interface ConnectionFunction<R> {
        R apply(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    public interface ConnectionConsumer {
        void accept(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    public interface StatementFunction<R> {
        R apply(Connection connection, Statement statement) throws SQLException;
    }

    @FunctionalInterface
    public interface StatementConsumer {
        void accept(Connection connection, Statement statement) throws SQLException;
    }

    @FunctionalInterface
    public interface PreparedStatementFunction<R> {
        R apply(Connection connection, PreparedStatement statement) throws SQLException;
    }

    @FunctionalInterface
    public interface PreparedStatementConsumer {
        void accept(Connection connection, PreparedStatement statement) throws SQLException;
    }
}

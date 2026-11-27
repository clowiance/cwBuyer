package dev.clowiance.buyer.database;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface SqlQuery<T> {

    T run(Connection connection) throws SQLException;
}

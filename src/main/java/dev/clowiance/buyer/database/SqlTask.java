package dev.clowiance.buyer.database;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface SqlTask {

    void run(Connection connection) throws SQLException;
}

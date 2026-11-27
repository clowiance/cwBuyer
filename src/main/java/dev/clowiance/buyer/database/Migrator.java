package dev.clowiance.buyer.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Logger;

// простые версионные миграции из db/V{n}__*.sql
public final class Migrator {

    private static final String[] SCRIPTS = {"db/V1__init.sql", "db/V2__levels.sql"};

    private final Database database;
    private final Logger log;

    public Migrator(Database database, Logger log) {
        this.database = database;
        this.log = log;
    }

    public void migrate() throws SQLException, IOException {
        database.execute(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE IF NOT EXISTS buyer_schema (version INT PRIMARY KEY)");
            }
        });
        int current = database.query(connection -> {
            try (Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery("SELECT COALESCE(MAX(version), 0) FROM buyer_schema")) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        });
        for (int i = current; i < SCRIPTS.length; i++) {
            int version = i + 1;
            String sql = read(SCRIPTS[i]);
            database.execute(connection -> {
                connection.setAutoCommit(false);
                try (Statement statement = connection.createStatement()) {
                    for (String part : sql.split(";")) {
                        if (!part.isBlank()) {
                            statement.execute(part);
                        }
                    }
                    try (PreparedStatement insert = connection
                            .prepareStatement("INSERT INTO buyer_schema (version) VALUES (?)")) {
                        insert.setInt(1, version);
                        insert.executeUpdate();
                    }
                    connection.commit();
                } catch (SQLException e) {
                    connection.rollback();
                    throw e;
                } finally {
                    connection.setAutoCommit(true);
                }
            });
            log.info("Применена миграция схемы v" + version);
        }
    }

    private String read(String resource) throws IOException {
        try (InputStream in = Migrator.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Нет ресурса миграции " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

package dev.clowiance.buyer.database.table;

import dev.clowiance.buyer.database.Database;

import lombok.RequiredArgsConstructor;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@RequiredArgsConstructor
public final class MetaTable {

    private final Database database;

    public Optional<String> get(String key) throws SQLException {
        return database.query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("SELECT value FROM buyer_meta WHERE key = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(rs.getString(1)) : Optional.<String>empty();
                }
            }
        });
    }

    public void set(String key, String value) throws SQLException {
        database.execute(connection -> {
            String sql = database.getType().upsert("buyer_meta", List.of("key"), List.of("key", "value"));
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, key);
                ps.setString(2, value);
                ps.executeUpdate();
            }
        });
    }
}

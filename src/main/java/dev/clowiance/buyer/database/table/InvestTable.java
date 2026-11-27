package dev.clowiance.buyer.database.table;

import dev.clowiance.buyer.database.Database;

import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
public final class InvestTable {

    public record State(int level, int progress) {
    }

    private final Database database;

    public State loadState() throws SQLException {
        return database.query(connection -> {
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT level, progress FROM buyer_invest_state WHERE id = 1")) {
                return rs.next() ? new State(rs.getInt(1), rs.getInt(2)) : new State(0, 0);
            }
        });
    }

    public Map<Material, Integer> loadBoosts() throws SQLException {
        return database.query(connection -> {
            Map<Material, Integer> boosts = new EnumMap<>(Material.class);
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT material, levels FROM buyer_invest_boost")) {
                while (rs.next()) {
                    Material material = Material.matchMaterial(rs.getString(1));
                    if (material != null) {
                        boosts.put(material, rs.getInt(2));
                    }
                }
            }
            return boosts;
        });
    }

    public void saveState(java.sql.Connection connection, State state) throws SQLException {
        String sql = database.getType().upsert("buyer_invest_state", List.of("id"), List.of("id", "level", "progress"));
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, 1);
            ps.setInt(2, state.level());
            ps.setInt(3, state.progress());
            ps.executeUpdate();
        }
    }

    public void saveBoost(java.sql.Connection connection, Material material, int levels) throws SQLException {
        String sql = database.getType().upsert("buyer_invest_boost", List.of("material"), List.of("material", "levels"));
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, material.name());
            ps.setInt(2, levels);
            ps.executeUpdate();
        }
    }
}

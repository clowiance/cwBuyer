package dev.clowiance.buyer.database.table;

import dev.clowiance.buyer.database.Database;
import dev.clowiance.buyer.model.profile.AutoSellMode;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.profile.BuyerProfile.ProfileSnapshot;
import dev.clowiance.buyer.model.profile.IgnoreMode;
import dev.clowiance.buyer.model.profile.MessageMode;
import dev.clowiance.buyer.model.profile.PressureEntry;
import dev.clowiance.buyer.model.profile.PurchaseWindow;
import dev.clowiance.buyer.model.profile.TooltipMode;

import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RequiredArgsConstructor
public final class ProfileTable {

    private static final List<String> COLUMNS = List.of(
            "uuid", "name", "points", "points_earned", "points_progress", "multiplier", "coins_earned", "balance",
            "level", "booster_percent", "booster_until", "auto_mode", "fast_sell", "ignore_mode",
            "tooltip_mode", "message_mode", "auto_filter", "updated_at");

    private final Database database;

    // true если профиль найден и заполнен
    public boolean load(BuyerProfile profile) throws SQLException {
        return database.query(connection -> {
            boolean found = false;
            try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM buyer_profiles WHERE uuid = ?")) {
                ps.setObject(1, profile.getUuid());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        found = true;
                        profile.restore(new ProfileSnapshot(profile.getUuid(), profile.getName(),
                                rs.getLong("points"), rs.getLong("points_earned"), rs.getLong("points_progress"),
                                rs.getDouble("multiplier"), rs.getDouble("coins_earned"), rs.getDouble("balance"),
                                rs.getInt("level"), rs.getInt("booster_percent"), rs.getLong("booster_until"),
                                AutoSellMode.parse(rs.getString("auto_mode")), rs.getBoolean("fast_sell"),
                                IgnoreMode.parse(rs.getString("ignore_mode")),
                                TooltipMode.parse(rs.getString("tooltip_mode")),
                                MessageMode.parse(rs.getString("message_mode")),
                                parseFilter(rs.getString("auto_filter")),
                                loadPressure(connection, profile.getUuid()),
                                loadCategoryPoints(connection, profile.getUuid())));
                    }
                }
            }
            profile.loadPurchases(loadPurchases(connection, profile.getUuid()));
            return found;
        });
    }

    public void save(ProfileSnapshot s) throws SQLException {
        database.execute(connection -> {
            connection.setAutoCommit(false);
            try {
                String sql = database.getType().upsert("buyer_profiles", List.of("uuid"), COLUMNS);
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    int i = 1;
                    ps.setObject(i++, s.uuid());
                    ps.setString(i++, s.name());
                    ps.setLong(i++, s.points());
                    ps.setLong(i++, s.pointsEarned());
                    ps.setLong(i++, s.pointsProgress());
                    ps.setDouble(i++, s.multiplier());
                    ps.setDouble(i++, s.coinsEarned());
                    ps.setDouble(i++, s.balance());
                    ps.setInt(i++, s.level());
                    ps.setInt(i++, s.boosterPercent());
                    ps.setLong(i++, s.boosterUntil());
                    ps.setString(i++, s.autoMode().name());
                    ps.setBoolean(i++, s.fastSell());
                    ps.setString(i++, s.ignoreMode().name());
                    ps.setString(i++, s.tooltipMode().name());
                    ps.setString(i++, s.messageMode().name());
                    ps.setString(i++, joinFilter(s.filter()));
                    ps.setLong(i, System.currentTimeMillis());
                    ps.executeUpdate();
                }
                savePressure(connection, s);
                saveCategoryPoints(connection, s);
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    // в колонке day хранится ключ окна цен: у сменных товаров номер периода цен, у редких ноль
    // у товара всегда одна строка, поэтому записи прошлых окон удаляются
    public void savePurchase(UUID uuid, String product, long windowKey, int count) throws SQLException {
        database.execute(connection -> {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM buyer_purchases WHERE uuid = ? AND product = ? AND day <> ?")) {
                    delete.setObject(1, uuid);
                    delete.setString(2, product);
                    delete.setLong(3, windowKey);
                    delete.executeUpdate();
                }
                String sql = database.getType().upsert("buyer_purchases", List.of("uuid", "product", "day"),
                        List.of("uuid", "product", "day", "amount"));
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setObject(1, uuid);
                    ps.setString(2, product);
                    ps.setLong(3, windowKey);
                    ps.setInt(4, count);
                    ps.executeUpdate();
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    // вайп: прогресс обнуляется, настройки игроков сохраняются
    public void wipe(double baseMultiplier) throws SQLException {
        database.execute(connection -> {
            connection.setAutoCommit(false);
            try (Statement st = connection.createStatement()) {
                st.execute("DELETE FROM buyer_pressure");
                st.execute("DELETE FROM buyer_purchases");
                st.execute("DELETE FROM buyer_category_points");
                st.execute("DELETE FROM buyer_item_totals");
                st.execute("DELETE FROM buyer_item_hourly");
                st.execute("DELETE FROM buyer_invest_boost");
                st.execute("DELETE FROM buyer_invest_state");
                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE buyer_profiles SET points = 0, points_earned = 0, points_progress = 0, multiplier = ?, "
                                + "coins_earned = 0, level = 0, booster_percent = 0, booster_until = 0")) {
                    ps.setDouble(1, baseMultiplier);
                    ps.executeUpdate();
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    private Map<Material, PressureEntry> loadPressure(Connection connection, UUID uuid) throws SQLException {
        Map<Material, PressureEntry> result = new EnumMap<>(Material.class);
        try (PreparedStatement ps = connection
                .prepareStatement("SELECT material, pressure, updated_at FROM buyer_pressure WHERE uuid = ?")) {
            ps.setObject(1, uuid);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Material material = Material.matchMaterial(rs.getString(1));
                    if (material != null) {
                        result.put(material, new PressureEntry(rs.getDouble(2), rs.getLong(3)));
                    }
                }
            }
        }
        return result;
    }

    private Map<String, Long> loadCategoryPoints(Connection connection, UUID uuid) throws SQLException {
        Map<String, Long> result = new HashMap<>();
        try (PreparedStatement ps = connection
                .prepareStatement("SELECT category, points FROM buyer_category_points WHERE uuid = ?")) {
            ps.setObject(1, uuid);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString(1), rs.getLong(2));
                }
            }
        }
        return result;
    }

    private Map<String, PurchaseWindow> loadPurchases(Connection connection, UUID uuid) throws SQLException {
        Map<String, PurchaseWindow> result = new HashMap<>();
        try (PreparedStatement ps = connection
                .prepareStatement("SELECT product, day, amount FROM buyer_purchases WHERE uuid = ?")) {
            ps.setObject(1, uuid);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString(1), new PurchaseWindow(rs.getLong(2), rs.getInt(3)));
                }
            }
        }
        return result;
    }

    private void savePressure(Connection connection, ProfileSnapshot s) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement("DELETE FROM buyer_pressure WHERE uuid = ?")) {
            delete.setObject(1, s.uuid());
            delete.executeUpdate();
        }
        if (s.pressure().isEmpty()) {
            return;
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO buyer_pressure (uuid, material, pressure, updated_at) VALUES (?,?,?,?)")) {
            for (Map.Entry<Material, PressureEntry> entry : s.pressure().entrySet()) {
                insert.setObject(1, s.uuid());
                insert.setString(2, entry.getKey().name());
                insert.setDouble(3, entry.getValue().getValue());
                insert.setLong(4, entry.getValue().getUpdatedAt());
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private void saveCategoryPoints(Connection connection, ProfileSnapshot s) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement("DELETE FROM buyer_category_points WHERE uuid = ?")) {
            delete.setObject(1, s.uuid());
            delete.executeUpdate();
        }
        if (s.categoryPoints().isEmpty()) {
            return;
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO buyer_category_points (uuid, category, points) VALUES (?,?,?)")) {
            for (Map.Entry<String, Long> entry : s.categoryPoints().entrySet()) {
                insert.setObject(1, s.uuid());
                insert.setString(2, entry.getKey());
                insert.setLong(3, entry.getValue());
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private static String joinFilter(Set<Material> filter) {
        StringBuilder out = new StringBuilder();
        for (Material material : filter) {
            if (!out.isEmpty()) {
                out.append(',');
            }
            out.append(material.name());
        }
        return out.toString();
    }

    private static Set<Material> parseFilter(String raw) {
        Set<Material> result = EnumSet.noneOf(Material.class);
        if (raw == null || raw.isBlank()) {
            return result;
        }
        for (String part : raw.split(",")) {
            Material material = Material.matchMaterial(part.trim());
            if (material != null) {
                result.add(material);
            }
        }
        return result;
    }
}

package dev.clowiance.buyer.database.table;

import dev.clowiance.buyer.database.Database;

import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

@RequiredArgsConstructor
public final class StatsTable {

    public record TotalRow(Material material, double coins, long items) {
    }

    public record BucketRow(Material material, long bucket, double coins, long items) {
    }

    private final Database database;

    public List<TotalRow> loadTotals() throws SQLException {
        return database.query(connection -> {
            List<TotalRow> rows = new java.util.ArrayList<>();
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT material, coins, items FROM buyer_item_totals")) {
                while (rs.next()) {
                    Material material = Material.matchMaterial(rs.getString(1));
                    if (material != null) {
                        rows.add(new TotalRow(material, rs.getDouble(2), rs.getLong(3)));
                    }
                }
            }
            return rows;
        });
    }

    public List<BucketRow> loadBuckets(long sinceBucket) throws SQLException {
        return database.query(connection -> {
            List<BucketRow> rows = new java.util.ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT material, bucket, coins, items FROM buyer_item_hourly WHERE bucket >= ?")) {
                ps.setLong(1, sinceBucket);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Material material = Material.matchMaterial(rs.getString(1));
                        if (material != null) {
                            rows.add(new BucketRow(material, rs.getLong(2), rs.getDouble(3), rs.getLong(4)));
                        }
                    }
                }
            }
            return rows;
        });
    }

    public void flush(List<TotalRow> totals, List<BucketRow> buckets) throws SQLException {
        database.execute(connection -> {
            connection.setAutoCommit(false);
            try {
                String totalsSql = database.getType().upsert("buyer_item_totals", List.of("material"),
                        List.of("material", "coins", "items"));
                try (PreparedStatement ps = connection.prepareStatement(totalsSql)) {
                    for (TotalRow row : totals) {
                        ps.setString(1, row.material().name());
                        ps.setDouble(2, row.coins());
                        ps.setLong(3, row.items());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                String hourlySql = database.getType().upsert("buyer_item_hourly", List.of("material", "bucket"),
                        List.of("material", "bucket", "coins", "items"));
                try (PreparedStatement ps = connection.prepareStatement(hourlySql)) {
                    for (BucketRow row : buckets) {
                        ps.setString(1, row.material().name());
                        ps.setLong(2, row.bucket());
                        ps.setDouble(3, row.coins());
                        ps.setLong(4, row.items());
                        ps.addBatch();
                    }
                    ps.executeBatch();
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

    public void purge(long beforeBucket) throws SQLException {
        database.execute(connection -> {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM buyer_item_hourly WHERE bucket < ?")) {
                ps.setLong(1, beforeBucket);
                ps.executeUpdate();
            }
        });
    }
}

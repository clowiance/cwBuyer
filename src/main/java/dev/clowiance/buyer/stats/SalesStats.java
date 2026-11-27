package dev.clowiance.buyer.stats;

import dev.clowiance.buyer.database.Database;
import dev.clowiance.buyer.database.table.StatsTable;
import dev.clowiance.buyer.database.table.StatsTable.BucketRow;
import dev.clowiance.buyer.database.table.StatsTable.TotalRow;

import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// статистика продаж по предметам: за вайп и за скользящие 72 часа
@RequiredArgsConstructor
public final class SalesStats {

    public static final int WINDOW_HOURS = 72;
    private static final long HOUR_MS = 3_600_000L;

    private final Database database;
    private final StatsTable table;

    private final Map<Material, Counter> counters = new EnumMap<>(Material.class);

    private static final class Counter {
        double totalCoins;
        long totalItems;
        // часовые корзины: час -> [монеты, штуки]
        final Map<Long, double[]> buckets = new java.util.HashMap<>();
        final Set<Long> dirtyBuckets = new HashSet<>();
        boolean dirtyTotals;
    }

    public synchronized void load(long now) throws SQLException {
        counters.clear();
        for (TotalRow row : table.loadTotals()) {
            Counter counter = counter(row.material());
            counter.totalCoins = row.coins();
            counter.totalItems = row.items();
        }
        long since = hour(now) - WINDOW_HOURS;
        for (BucketRow row : table.loadBuckets(since)) {
            counter(row.material()).buckets.put(row.bucket(), new double[]{row.coins(), row.items()});
        }
    }

    public synchronized void record(Material material, int items, double coins, long now) {
        Counter counter = counter(material);
        counter.totalCoins += coins;
        counter.totalItems += items;
        counter.dirtyTotals = true;
        long hour = hour(now);
        double[] bucket = counter.buckets.computeIfAbsent(hour, h -> new double[2]);
        bucket[0] += coins;
        bucket[1] += items;
        counter.dirtyBuckets.add(hour);
    }

    public synchronized double soldCoinsTotal(Material material) {
        Counter counter = counters.get(material);
        return counter == null ? 0 : counter.totalCoins;
    }

    public synchronized double soldCoinsWindow(Material material, long now) {
        Counter counter = counters.get(material);
        if (counter == null) {
            return 0;
        }
        long since = hour(now) - WINDOW_HOURS + 1;
        double sum = 0;
        for (Map.Entry<Long, double[]> entry : counter.buckets.entrySet()) {
            if (entry.getKey() >= since) {
                sum += entry.getValue()[0];
            }
        }
        return sum;
    }

    // изменения копируются под замком, запись идет в очередь без блокировки игровых потоков
    public void flushAsync(long now) {
        List<TotalRow> totals = new ArrayList<>();
        List<BucketRow> buckets = new ArrayList<>();
        synchronized (this) {
            for (Map.Entry<Material, Counter> entry : counters.entrySet()) {
                Counter counter = entry.getValue();
                if (counter.dirtyTotals) {
                    totals.add(new TotalRow(entry.getKey(), counter.totalCoins, counter.totalItems));
                    counter.dirtyTotals = false;
                }
                for (long hour : counter.dirtyBuckets) {
                    double[] bucket = counter.buckets.get(hour);
                    if (bucket != null) {
                        buckets.add(new BucketRow(entry.getKey(), hour, bucket[0], (long) bucket[1]));
                    }
                }
                counter.dirtyBuckets.clear();
                long oldest = hour(now) - WINDOW_HOURS;
                counter.buckets.keySet().removeIf(hour -> hour < oldest);
            }
        }
        long purgeBefore = hour(now) - WINDOW_HOURS;
        database.submit("статистика", connection -> {
            if (!totals.isEmpty() || !buckets.isEmpty()) {
                table.flush(totals, buckets);
            }
            table.purge(purgeBefore);
        });
    }

    public void flushBlocking(long now) {
        flushAsync(now);
    }

    public synchronized void clear() {
        counters.clear();
    }

    private Counter counter(Material material) {
        return counters.computeIfAbsent(material, m -> new Counter());
    }

    private static long hour(long now) {
        return now / HOUR_MS;
    }
}

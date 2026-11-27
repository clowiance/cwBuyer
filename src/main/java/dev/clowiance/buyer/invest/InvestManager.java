package dev.clowiance.buyer.invest;

import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.configuration.data.InvestSettings;
import dev.clowiance.buyer.database.Database;
import dev.clowiance.buyer.database.table.InvestTable;
import dev.clowiance.buyer.economy.Economy;
import dev.clowiance.buyer.model.catalog.ItemCatalog;
import dev.clowiance.buyer.model.catalog.SellableItem;
import dev.clowiance.buyer.util.Live;

import lombok.RequiredArgsConstructor;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.sql.SQLException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

// общая для сервера инвестиция «товар скупщика»: каждый уровень поднимает цену случайного ресурса
@RequiredArgsConstructor
public final class InvestManager {

    public record Purchase(int bought, double spent, int levelsGained, List<Material> boosted) {
    }

    private final Database database;
    private final InvestTable table;
    private final Live<Settings> settings;
    private final Live<ItemCatalog> catalog;
    private final Live<Economy> economy;

    private final Object lock = new Object();
    private final Map<Material, Integer> boosts = new EnumMap<>(Material.class);
    private int level;
    private int progress;

    public void load() throws SQLException {
        var state = table.loadState();
        var loaded = table.loadBoosts();
        synchronized (lock) {
            level = state.level();
            progress = state.progress();
            boosts.clear();
            boosts.putAll(loaded);
        }
    }

    public void reset() {
        synchronized (lock) {
            level = 0;
            progress = 0;
            boosts.clear();
        }
    }

    public int level() {
        synchronized (lock) {
            return level;
        }
    }

    public int progress() {
        synchronized (lock) {
            return progress;
        }
    }

    public boolean maxed() {
        return level() >= settings.get().invest().maxLevel();
    }

    // цена одного очка инвестиций растет вместе с уровнем
    public double pointPrice() {
        InvestSettings invest = settings.get().invest();
        return Math.round(invest.startPrice() * (1.0 + invest.priceGrowth() * level()));
    }

    public double priceBoost(Material material) {
        synchronized (lock) {
            Integer levels = boosts.get(material);
            return levels == null ? 1.0 : 1.0 + levels * settings.get().invest().boostPerLevel();
        }
    }

    public int boostLevels(Material material) {
        synchronized (lock) {
            return boosts.getOrDefault(material, 0);
        }
    }

    // покупает до count очков, останавливаясь на нехватке монет или максимальном уровне
    public Optional<Purchase> buy(Player player, int count) {
        InvestSettings invest = settings.get().invest();
        synchronized (lock) {
            int bought = 0;
            double spent = 0;
            int gained = 0;
            List<Material> boosted = new java.util.ArrayList<>();

            while (bought < count && level < invest.maxLevel()) {
                double price = pointPriceLocked(invest);
                if (!economy.get().withdraw(player, price)) {
                    break;
                }
                spent += price;
                bought++;
                progress++;
                if (progress >= invest.pointsPerLevel()) {
                    progress = 0;
                    level++;
                    gained++;
                    pickBoost().ifPresent(material -> {
                        boosts.merge(material, 1, Integer::sum);
                        boosted.add(material);
                    });
                }
            }
            if (bought == 0) {
                return Optional.empty();
            }
            persistLocked(boosted);
            return Optional.of(new Purchase(bought, spent, gained, boosted));
        }
    }

    private double pointPriceLocked(InvestSettings invest) {
        return Math.round(invest.startPrice() * (1.0 + invest.priceGrowth() * level));
    }

    private Optional<Material> pickBoost() {
        List<SellableItem> items = catalog.get().all();
        if (items.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(items.get(ThreadLocalRandom.current().nextInt(items.size())).material());
    }

    private void persistLocked(List<Material> boosted) {
        var state = new InvestTable.State(level, progress);
        Map<Material, Integer> changed = new EnumMap<>(Material.class);
        for (Material material : boosted) {
            changed.put(material, boosts.get(material));
        }
        database.submit("инвестиции", connection -> {
            table.saveState(connection, state);
            for (var entry : changed.entrySet()) {
                table.saveBoost(connection, entry.getKey(), entry.getValue());
            }
        });
    }
}

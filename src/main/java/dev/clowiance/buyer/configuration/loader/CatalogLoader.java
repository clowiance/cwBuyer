package dev.clowiance.buyer.configuration.loader;

import dev.clowiance.buyer.model.catalog.Category;
import dev.clowiance.buyer.model.catalog.ItemCatalog;
import dev.clowiance.buyer.model.catalog.SellableItem;
import dev.clowiance.buyer.util.Text;

import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

@UtilityClass
public class CatalogLoader {

    public ItemCatalog load(FileConfiguration file, Logger log) {
        List<Double> thresholds = file.getDoubleList("difficulty-thresholds");
        if (thresholds.isEmpty()) {
            thresholds = List.of(20.0, 60.0, 450.0, 1500.0);
        }
        List<Category> categories = new ArrayList<>();
        List<SellableItem> items = new ArrayList<>();

        ConfigurationSection root = file.getConfigurationSection("categories");
        if (root == null) {
            log.warning("В items.yml нет секции categories");
            return new ItemCatalog(categories, items);
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) {
                continue;
            }
            Material icon = Material.matchMaterial(section.getString("icon", "CHEST"));
            Category category = new Category(id, section.getString("name", id), icon == null ? Material.CHEST : icon);
            categories.add(category);

            ConfigurationSection list = section.getConfigurationSection("items");
            if (list == null) {
                continue;
            }
            for (String key : list.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                if (material == null || !material.isItem()) {
                    log.warning("items.yml: неизвестный предмет " + key + " в версии этого сервера, пропущен");
                    continue;
                }
                ConfigurationSection entry = list.getConfigurationSection(key);
                double price = entry != null ? entry.getDouble("price") : list.getDouble(key);
                if (price <= 0) {
                    log.warning("items.yml: некорректная цена у " + key);
                    continue;
                }
                String name = entry != null ? entry.getString("name", Text.prettify(key)) : Text.prettify(key);
                int difficulty = entry != null && entry.contains("difficulty")
                        ? Math.max(1, Math.min(5, entry.getInt("difficulty")))
                        : difficultyFor(price, thresholds);
                items.add(new SellableItem(material, category, name, price, difficulty));
            }
        }
        return new ItemCatalog(categories, items);
    }

    // звезды от 1 до 5 по порогам цены
    public int difficultyFor(double price, List<Double> thresholds) {
        int stars = 1;
        for (double threshold : thresholds) {
            if (price > threshold) {
                stars++;
            }
        }
        return Math.min(5, stars);
    }
}

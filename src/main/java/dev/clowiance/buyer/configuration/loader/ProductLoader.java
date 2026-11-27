package dev.clowiance.buyer.configuration.loader;

import dev.clowiance.buyer.model.shop.ProductKind;
import dev.clowiance.buyer.model.shop.ProductPool;
import dev.clowiance.buyer.model.shop.ShopProduct;
import dev.clowiance.buyer.model.shop.ShopProduct.ItemSpec;

import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

@UtilityClass
public class ProductLoader {

    public List<ShopProduct> load(FileConfiguration file, Logger log) {
        List<ShopProduct> result = new ArrayList<>();
        ConfigurationSection root = file.getConfigurationSection("products");
        if (root == null) {
            log.warning("В shop.yml нет секции products");
            return result;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            try {
                result.add(parse(id, s));
            } catch (IllegalArgumentException e) {
                log.warning("shop.yml: товар " + id + " пропущен: " + e.getMessage());
            }
        }
        return result;
    }

    private ShopProduct parse(String id, ConfigurationSection s) {
        ProductPool pool = ProductPool.valueOf(s.getString("pool", "DAILY").toUpperCase());
        ProductKind kind = ProductKind.valueOf(s.getString("kind", "ITEM").toUpperCase());
        Material icon = material(s.getString("icon"), "icon");
        long price = s.getLong("price");
        if (price <= 0) {
            throw new IllegalArgumentException("price должен быть больше нуля");
        }

        ConfigurationSection booster = s.getConfigurationSection("booster");
        int percent = booster == null ? 0 : booster.getInt("percent");
        int minutes = booster == null ? 0 : booster.getInt("minutes");
        if (kind == ProductKind.BOOSTER && (percent <= 0 || minutes <= 0)) {
            throw new IllegalArgumentException("у бустера нужны percent и minutes");
        }
        int experience = s.getInt("experience");
        if (kind == ProductKind.EXPERIENCE && experience <= 0) {
            throw new IllegalArgumentException("у опыта нужно experience");
        }
        ItemSpec spec = null;
        ConfigurationSection item = s.getConfigurationSection("item");
        if (item != null) {
            Map<String, Integer> enchants = new LinkedHashMap<>();
            ConfigurationSection ench = item.getConfigurationSection("enchants");
            if (ench != null) {
                for (String key : ench.getKeys(false)) {
                    enchants.put(key, ench.getInt(key));
                }
            }
            spec = new ItemSpec(material(item.getString("material"), "item.material"),
                    Math.max(1, item.getInt("amount", 1)), item.getString("name", ""),
                    item.getStringList("lore"), enchants, item.getBoolean("unbreakable"));
        }
        if (kind == ProductKind.ITEM && spec == null) {
            throw new IllegalArgumentException("у предмета нужна секция item");
        }
        return new ShopProduct(id, pool, kind, icon, s.getString("name", id), s.getStringList("lore"),
                price, percent, minutes, experience, spec,
                s.getStringList("commands"));
    }

    private Material material(String name, String field) {
        Material material = name == null ? null : Material.matchMaterial(name);
        if (material == null) {
            throw new IllegalArgumentException("неизвестный материал в поле " + field + ": " + name);
        }
        return material;
    }
}

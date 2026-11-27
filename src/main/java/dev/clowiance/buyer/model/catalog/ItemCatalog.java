package dev.clowiance.buyer.model.catalog;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// неизменяемый каталог скупаемых предметов, порядок как в items.yml
public final class ItemCatalog {

    private final Map<Material, SellableItem> byMaterial = new EnumMap<>(Material.class);
    private final Map<String, Category> categories = new LinkedHashMap<>();
    private final List<SellableItem> ordered = new ArrayList<>();

    public ItemCatalog(List<Category> categoryList, List<SellableItem> items) {
        for (Category category : categoryList) {
            categories.put(category.id(), category);
        }
        for (SellableItem item : items) {
            if (byMaterial.putIfAbsent(item.material(), item) == null) {
                ordered.add(item);
            }
        }
    }

    public SellableItem find(Material material) {
        return byMaterial.get(material);
    }

    public boolean contains(Material material) {
        return byMaterial.containsKey(material);
    }

    public List<SellableItem> all() {
        return Collections.unmodifiableList(ordered);
    }

    public List<Category> categories() {
        return List.copyOf(categories.values());
    }

    public List<SellableItem> inCategory(Category category) {
        return ordered.stream().filter(item -> item.category().equals(category)).toList();
    }

    public int size() {
        return ordered.size();
    }
}

package dev.clowiance.buyer.model.catalog;

import org.bukkit.Material;

public record SellableItem(Material material, Category category, String name, double basePrice, int difficulty) {
}

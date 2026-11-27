package dev.clowiance.buyer.model.sale;

import org.bukkit.Material;

// pressureAfter нужен только при фиксации продажи
public record SaleLine(Material material, String category, int amount, double coins, long points,
                       double coefficient, double pressureAfter) {
}

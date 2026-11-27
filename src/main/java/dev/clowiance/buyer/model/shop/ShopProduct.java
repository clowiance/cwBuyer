package dev.clowiance.buyer.model.shop;

import org.bukkit.Material;

import java.util.List;
import java.util.Map;

public record ShopProduct(
        String id,
        ProductPool pool,
        ProductKind kind,
        Material icon,
        String name,
        List<String> lore,
        long basePrice,
        int boosterPercent,
        int boosterMinutes,
        int experience,
        ItemSpec item,
        List<String> commands
) {

    public record ItemSpec(Material material, int amount, String name, List<String> lore,
                           Map<String, Integer> enchants, boolean unbreakable) {
    }
}

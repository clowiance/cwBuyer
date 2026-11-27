package dev.clowiance.buyer.menu;

import dev.clowiance.buyer.util.ItemBuilder;

import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

@UtilityClass
public class MenuItems {

    public ItemStack filler() {
        return ItemBuilder.of(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();
    }

    // замок на закрытых слотах витрины
    public ItemStack locked() {
        return ItemBuilder.of(Material.BLACK_STAINED_GLASS_PANE).name(" ").build();
    }

    public ItemStack side() {
        return ItemBuilder.of(Material.ORANGE_STAINED_GLASS_PANE).name(" ").build();
    }

    // звезды сложности: ★★★☆☆
    public String stars(int count) {
        return "&e" + "★".repeat(count) + "&8" + "☆".repeat(5 - count);
    }
}

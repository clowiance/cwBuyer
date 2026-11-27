package dev.clowiance.buyer.util;

import lombok.experimental.UtilityClass;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

@UtilityClass
public class Items {

    // «чистый» предмет без названия, лора, чар и своих данных, такие и скупаются
    public boolean isPlain(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        if (!stack.hasItemMeta()) {
            return true;
        }
        ItemMeta meta = stack.getItemMeta();
        return meta == null
                || !meta.hasDisplayName()
                && !meta.hasLore()
                && !meta.hasEnchants()
                && !meta.isUnbreakable()
                && meta.getItemFlags().isEmpty()
                && meta.getPersistentDataContainer().isEmpty();
    }

    // дописывает строки в конец описания готового предмета
    public ItemStack appendLore(ItemStack stack, java.util.List<String> lines) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        java.util.List<String> lore = meta.hasLore() ? new java.util.ArrayList<>(meta.getLore()) : new java.util.ArrayList<>();
        for (String line : lines) {
            lore.add("\u00a7r" + Text.color(line));
        }
        meta.setLore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    public ItemStack rename(ItemStack stack, String name) {
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("\u00a7r" + Text.color(name));
            stack.setItemMeta(meta);
        }
        return stack;
    }
}

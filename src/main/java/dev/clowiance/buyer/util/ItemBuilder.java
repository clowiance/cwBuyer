package dev.clowiance.buyer.util;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;

import java.util.ArrayList;
import java.util.List;

public final class ItemBuilder {

    private static final String RESET = "§r";

    private final ItemStack stack;
    private String name;
    private final List<String> lore = new ArrayList<>();
    private boolean glow;
    private boolean unbreakable;
    private boolean hideEnchants = true;
    private boolean hideExtras = true;
    private String headTexture = "";

    private ItemBuilder(Material material, int amount) {
        this.stack = new ItemStack(material, Math.max(1, amount));
    }

    public static ItemBuilder of(Material material) {
        return new ItemBuilder(material, 1);
    }

    public static ItemBuilder of(Material material, int amount) {
        return new ItemBuilder(material, amount);
    }

    public ItemBuilder name(String name) {
        this.name = name == null || name.isEmpty() ? null : name;
        return this;
    }

    public ItemBuilder lore(List<String> lines) {
        lore.addAll(lines);
        return this;
    }

    public ItemBuilder lore(String... lines) {
        lore.addAll(List.of(lines));
        return this;
    }

    public ItemBuilder glow(boolean glow) {
        this.glow = glow;
        return this;
    }

    // у предметов, которые выдаются игроку, чары должны быть видны
    public ItemBuilder hideEnchants(boolean hide) {
        this.hideEnchants = hide;
        return this;
    }

    // дополнительная строка вроде названия пластинки
    public ItemBuilder hideExtras(boolean hide) {
        this.hideExtras = hide;
        return this;
    }

    public ItemBuilder headTexture(String base64) {
        this.headTexture = base64 == null ? "" : base64;
        return this;
    }

    public ItemBuilder unbreakable(boolean unbreakable) {
        this.unbreakable = unbreakable;
        return this;
    }

    public ItemBuilder enchant(Enchantment enchantment, int level) {
        stack.addUnsafeEnchantment(enchantment, level);
        return this;
    }

    public ItemBuilder tag(NamespacedKey key, String value) {
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, value);
            stack.setItemMeta(meta);
        }
        return this;
    }

    public ItemStack build() {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (name != null) {
            meta.setDisplayName(RESET + Text.color(name));
        }
        if (!lore.isEmpty()) {
            List<String> colored = new ArrayList<>(lore.size());
            for (String line : lore) {
                colored.add(RESET + Text.color(line));
            }
            meta.setLore(colored);
        }
        if (glow) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        }
        if (unbreakable) {
            meta.setUnbreakable(true);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        if (hideEnchants || glow) {
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        if (unbreakable || hideEnchants) {
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        }
        if (hideExtras) {
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        }
        if (meta instanceof SkullMeta skull && !headTexture.isEmpty()) {
            SkullTextures.apply(skull, headTexture);
        }
        stack.setItemMeta(meta);
        return stack;
    }
}

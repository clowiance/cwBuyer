package dev.clowiance.buyer.util;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

public final class Keys {

    public final NamespacedKey product;

    public Keys(Plugin plugin) {
        this.product = new NamespacedKey(plugin, "product");
    }
}

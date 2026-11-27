package dev.clowiance.buyer.shop;

import dev.clowiance.buyer.model.shop.ShopProduct;
import dev.clowiance.buyer.model.shop.ShopProduct.ItemSpec;
import dev.clowiance.buyer.task.Runner;
import dev.clowiance.buyer.util.ItemBuilder;
import dev.clowiance.buyer.util.Keys;

import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

// выдача купленного товара, вызывается в потоке игрока
@RequiredArgsConstructor
public final class ProductDelivery {

    private final Runner runner;
    private final Keys keys;
    private final Logger log;

    public void deliver(Player player, ShopProduct product) {
        switch (product.kind()) {
            case EXPERIENCE -> player.giveExp(product.experience());
            case ITEM -> giveItem(player, product);
            case BOOSTER, COMMAND -> {
                // бустер применяет магазин, команды ниже
            }
        }
        runCommands(player, product);
    }

    private void giveItem(Player player, ShopProduct product) {
        ItemStack stack = createItem(product);
        if (stack == null) {
            return;
        }
        // что не влезло, падает под ноги
        player.getInventory().addItem(stack).values()
                .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
    }

    // предмет товара целиком, им же показывается иконка в магазине
    public ItemStack createItem(ShopProduct product) {
        ItemSpec spec = product.item();
        if (spec == null) {
            return null;
        }
        ItemBuilder builder = ItemBuilder.of(spec.material(), spec.amount())
                .hideEnchants(false)
                .hideExtras(false)
                .name(spec.name())
                .lore(spec.lore())
                .unbreakable(spec.unbreakable())
                .tag(keys.product, product.id());
        for (Map.Entry<String, Integer> entry : spec.enchants().entrySet()) {
            Enchantment enchantment = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(entry.getKey().toLowerCase(Locale.ROOT)));
            if (enchantment == null) {
                log.warning("Неизвестные чары " + entry.getKey() + " у товара " + product.id());
                continue;
            }
            builder.enchant(enchantment, entry.getValue());
        }
        return builder.build();
    }

    private void runCommands(Player player, ShopProduct product) {
        if (product.commands().isEmpty()) {
            return;
        }
        // консольные команды на folia разрешены только из глобального региона
        runner.runGlobal(() -> {
            for (String command : product.commands()) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        command.replace("%player%", player.getName()).replace("%uuid%", player.getUniqueId().toString()));
            }
        });
    }
}

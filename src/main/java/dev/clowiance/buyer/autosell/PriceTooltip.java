package dev.clowiance.buyer.autosell;

import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.model.catalog.ItemCatalog;
import dev.clowiance.buyer.model.catalog.SellableItem;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.profile.TooltipMode;
import dev.clowiance.buyer.sale.SaleCalculator;
import dev.clowiance.buyer.util.Live;
import dev.clowiance.buyer.util.Numbers;
import dev.clowiance.buyer.util.actionbar.ActionBar;

import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

// подсказка цены предмета в руке через экшнбар, лор настоящих предметов не трогаем
@RequiredArgsConstructor
public final class PriceTooltip {

    private final Live<ItemCatalog> catalog;
    private final Live<Settings> settings;
    private final SaleCalculator calculator;
    private final Messages messages;

    // таймер игрока: подсказка для предмета в руке только в режиме «везде»
    public void show(Player player, BuyerProfile profile) {
        if (profile.getTooltipMode() != TooltipMode.EVERYWHERE) {
            return;
        }
        showFor(player, profile, player.getInventory().getItemInMainHand());
    }

    // подсказка для предмета в меню скупщика, работает в режимах «везде» и «только в меню»
    public void showInMenu(Player player, BuyerProfile profile, ItemStack stack) {
        if (profile.getTooltipMode() != TooltipMode.NEVER) {
            showFor(player, profile, stack);
        }
    }

    private void showFor(Player player, BuyerProfile profile, ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return;
        }
        SellableItem item = catalog.get().find(stack.getType());
        if (item == null) {
            return;
        }
        double unit = calculator.unitPrice(profile, item, System.currentTimeMillis());
        ActionBar.send(player, messages.text("tooltip.price",
                "item", item.name(),
                "unit", Numbers.format(Numbers.round1(unit)),
                "stack", Numbers.format(Numbers.round1(unit * stack.getAmount())),
                "coin", settings.get().currency().coin()));
    }
}

package dev.clowiance.buyer.menu.impl;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.invest.InvestManager;
import dev.clowiance.buyer.invest.InvestManager.Purchase;
import dev.clowiance.buyer.menu.Menu;
import dev.clowiance.buyer.menu.MenuItems;
import dev.clowiance.buyer.util.ItemBuilder;
import dev.clowiance.buyer.util.Numbers;
import dev.clowiance.buyer.util.Text;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

public final class InvestMenu extends Menu {

    private static final int SLOT_INVEST = 13;
    private static final int SHIFT_BATCH = 10;

    public InvestMenu(BuyerContext ctx, Player player) {
        super(ctx, player, 3);
    }

    @Override
    protected String title() {
        return ctx.getMessages().text("menu.invest.title");
    }

    @Override
    protected void render() {
        for (int slot = 0; slot < size(); slot++) {
            set(slot, MenuItems.filler());
        }
        set(SLOT_INVEST, icon(), this::onInvest);
    }

    private ItemStack icon() {
        Messages msg = ctx.getMessages();
        InvestManager invest = ctx.getInvest();
        var settings = ctx.getSettings().get();
        String coin = settings.currency().coin();
        return ItemBuilder.of(Material.DIAMOND)
                .name(msg.text("menu.invest.name", "level", invest.level(), "max", settings.invest().maxLevel()))
                .lore(msg.list(invest.maxed() ? "menu.invest.lore-max" : "menu.invest.lore",
                        "progress", invest.progress(),
                        "need", settings.invest().pointsPerLevel(),
                        "price", Numbers.format(invest.pointPrice()),
                        "coin", coin,
                        "batch", SHIFT_BATCH))
                .build();
    }

    private void onInvest(InventoryClickEvent event) {
        Messages msg = ctx.getMessages();
        var settings = ctx.getSettings().get();
        InvestManager invest = ctx.getInvest();
        if (invest.maxed()) {
            msg.send(player, "invest.maxed");
            return;
        }
        Optional<Purchase> result = invest.buy(player, event.isShiftClick() ? SHIFT_BATCH : 1);
        if (result.isEmpty()) {
            msg.send(player, "invest.no-money", "price", Numbers.format(invest.pointPrice()),
                    "coin", settings.currency().coin());
            return;
        }
        Purchase purchase = result.get();
        msg.send(player, "invest.bought", "count", purchase.bought(),
                "spent", Numbers.format(purchase.spent()), "coin", settings.currency().coin());
        if (purchase.levelsGained() > 0) {
            msg.send(player, "invest.level-up", "level", invest.level());
            if (settings.invest().reveal()) {
                for (Material material : purchase.boosted()) {
                    var item = ctx.getCatalog().get().find(material);
                    String name = item == null ? Text.prettify(material.name()) : item.name();
                    msg.send(player, "invest.boosted", "item", name,
                            "percent", Math.round(settings.invest().boostPerLevel() * 100));
                }
            }
        }
        refresh();
    }
}

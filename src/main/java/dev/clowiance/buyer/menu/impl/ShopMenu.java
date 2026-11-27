package dev.clowiance.buyer.menu.impl;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.configuration.data.CurrencySettings;
import dev.clowiance.buyer.menu.Menu;
import dev.clowiance.buyer.menu.MenuItems;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.shop.ProductKind;
import dev.clowiance.buyer.model.shop.ShopProduct;
import dev.clowiance.buyer.shop.ShopManager;
import dev.clowiance.buyer.shop.ShopManager.PurchaseResult;
import dev.clowiance.buyer.shop.ShopManager.RefreshStatus;
import dev.clowiance.buyer.shop.ShopManager.Showcase;
import dev.clowiance.buyer.util.ItemBuilder;
import dev.clowiance.buyer.util.Items;
import dev.clowiance.buyer.util.Numbers;
import dev.clowiance.buyer.util.TimeFormat;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// редкие товары в верхнем ряду витрины, сменные и опыт ниже, замки на предложениях за уровни
public final class ShopMenu extends Menu {

    private static final int SLOT_POSSIBLE = 0;
    private static final int SLOT_BALANCE = 4;
    private static final int[] RARE_SLOTS = {11, 12, 13, 14, 15};
    private static final int[] ROTATING_SLOTS = {20, 21, 22, 23, 24};
    private static final int SLOT_EXPERIENCE = 25;
    private static final int SLOT_ABOUT = 37;
    private static final int SLOT_REFRESH = 40;
    private static final int SLOT_BACK = 43;

    private final BuyerProfile profile;

    public ShopMenu(BuyerContext ctx, Player player, BuyerProfile profile) {
        super(ctx, player, 5);
        this.profile = profile;
    }

    @Override
    protected String title() {
        return ctx.getMessages().text("menu.shop.title");
    }

    @Override
    protected void render() {
        Messages msg = ctx.getMessages();
        ShopManager shop = ctx.getShop();
        CurrencySettings currency = ctx.getSettings().get().currency();

        // тёмные клетки верхнего и нижнего ряда, оранжевые по бокам
        for (int slot = 0; slot < 9; slot++) {
            set(slot, MenuItems.filler());
        }
        for (int slot = 36; slot < 45; slot++) {
            set(slot, MenuItems.filler());
        }
        for (int slot : new int[]{9, 17, 18, 26, 27, 35}) {
            set(slot, MenuItems.side());
        }
        getInventory().setItem(SLOT_POSSIBLE, null);
        getInventory().setItem(SLOT_BALANCE, null);

        set(SLOT_POSSIBLE, ItemBuilder.of(Material.COMPASS).name(msg.text("menu.shop.possible.name"))
                .lore(msg.list("menu.shop.possible.lore")).build(),
                event -> openNext(new ShopPreviewMenu(ctx, player, profile)));
        set(SLOT_BALANCE, ItemBuilder.of(Material.LODESTONE).name(msg.text("menu.shop.balance.name"))
                .lore(msg.list("menu.shop.balance.lore",
                        "points", Numbers.format(profile.getPoints()),
                        "earned", Numbers.format(profile.getPointsEarned()),
                        "point", currency.point(),
                        "shuffle", TimeFormat.clock(shop.untilShuffle()))).build(),
                event -> openNext(new SellMenu(ctx, player, profile)));

        Showcase showcase = shop.showcase();
        for (int i = 0; i < RARE_SLOTS.length && i < showcase.rare().size(); i++) {
            placeProduct(RARE_SLOTS[i], showcase.rare().get(i));
        }
        int unlocked = shop.unlockedSlots(profile);
        for (int i = 0; i < ROTATING_SLOTS.length && i < shop.totalRotatingSlots(); i++) {
            if (i < unlocked && i < showcase.rotating().size()) {
                placeProduct(ROTATING_SLOTS[i], showcase.rotating().get(i));
            } else if (i >= unlocked) {
                set(ROTATING_SLOTS[i], lockedIcon(shop.unlockLevel(i)),
                        event -> openNext(new LevelsMenu(ctx, player, profile)));
            }
        }
        if (showcase.experience() != null) {
            placeProduct(SLOT_EXPERIENCE, showcase.experience());
        }

        set(SLOT_ABOUT, aboutIcon());
        set(SLOT_REFRESH, refreshIcon(), event -> refreshOffers());
        set(SLOT_BACK, backIcon(), event -> openNext(new SellMenu(ctx, player, profile)));
    }

    private void placeProduct(int slot, ShopProduct product) {
        set(slot, productIcon(product), event -> buy(product));
    }

    private ItemStack lockedIcon(int level) {
        Messages msg = ctx.getMessages();
        return ItemBuilder.of(Material.BLACK_STAINED_GLASS_PANE).name(msg.text("menu.shop.locked.name"))
                .lore(msg.list("menu.shop.locked.lore", "level", level)).build();
    }

    private ItemStack aboutIcon() {
        Messages msg = ctx.getMessages();
        var settings = ctx.getSettings().get();
        return ItemBuilder.of(Material.BOOK).name(msg.text("menu.shop.about.name"))
                .lore(msg.list("menu.shop.about.lore",
                        "growth", Math.round(settings.shop().purchaseGrowth() * 100),
                        "resets", settings.shop().repricesPerDay(),
                        "coin", settings.currency().coin())).build();
    }

    private ItemStack refreshIcon() {
        Messages msg = ctx.getMessages();
        String coin = ctx.getSettings().get().currency().coin();
        long cost = ctx.getShop().refreshCost();
        double balance = ctx.getEconomy().get().balance(player);
        boolean enough = balance >= cost;
        ItemBuilder builder = ItemBuilder.of(Material.CLOCK).name(msg.text("menu.shop.refresh.name"))
                .lore("")
                .lore(msg.text(enough ? "menu.requirement.coins.ok" : "menu.requirement.coins.no",
                        "have", Numbers.shortFormat(balance), "need", Numbers.shortFormat(cost), "coin", coin))
                .lore(msg.list("menu.shop.refresh.lore-body"))
                .lore(msg.list(enough ? "menu.shop.refresh.state-ok" : "menu.shop.refresh.state-no"));
        return builder.build();
    }

    // иконка: готовый предмет с чарами или материал-значок, снизу цена, сброс и состояние
    private ItemStack productIcon(ShopProduct product) {
        Messages msg = ctx.getMessages();
        ShopManager shop = ctx.getShop();
        CurrencySettings currency = ctx.getSettings().get().currency();
        long price = shop.price(profile, product);
        boolean enough = profile.getPoints() >= price;

        ItemStack stack = product.kind() == ProductKind.ITEM ? ctx.getDelivery().createItem(product) : null;
        if (stack == null) {
            stack = ItemBuilder.of(product.icon()).lore(product.lore()).build();
        }
        Items.rename(stack, product.name());

        List<String> lines = new ArrayList<>();
        lines.add("");
        lines.add(msg.text(enough ? "menu.requirement.shop-points.ok" : "menu.requirement.shop-points.no",
                "have", Numbers.shortFormat(profile.getPoints()), "need", Numbers.shortFormat(price),
                "point", currency.point()));
        lines.add("");
        Optional<Duration> reset = shop.untilPriceReset(product);
        lines.add(reset.map(left -> msg.text("menu.shop.product.reset", "time", TimeFormat.clock(left)))
                .orElse(msg.text("menu.shop.product.reset-wipe")));
        lines.add("");
        lines.add(msg.text(enough ? "menu.shop.product.state-click" : "menu.shop.product.state-no"));
        return Items.appendLore(stack, lines);
    }

    private void buy(ShopProduct product) {
        Messages msg = ctx.getMessages();
        CurrencySettings currency = ctx.getSettings().get().currency();
        PurchaseResult result = ctx.getShop().buy(player, profile, product.id());
        switch (result.status()) {
            case OK -> msg.send(player, "shop.bought", "product", result.product().name(),
                    "price", Numbers.format(result.price()), "point", currency.point());
            case CLOSED -> msg.send(player, "shop.closed", "time", TimeFormat.format(ctx.getWipe().untilShopOpens()));
            case NOT_ENOUGH_POINTS -> msg.send(player, "shop.no-points", "point", currency.point());
            case NOT_AVAILABLE -> msg.send(player, "shop.unavailable");
            case UNKNOWN -> msg.send(player, "shop.unknown");
        }
        refresh();
    }

    // платное обновление сменных товаров для всех игроков
    private void refreshOffers() {
        Messages msg = ctx.getMessages();
        CurrencySettings currency = ctx.getSettings().get().currency();
        long cost = ctx.getShop().refreshCost();
        RefreshStatus status = ctx.getShop().refresh(player);
        switch (status) {
            case OK -> msg.send(player, "shop.refreshed", "cost", Numbers.format(cost), "coin", currency.coin());
            case CLOSED -> msg.send(player, "shop.closed", "time", TimeFormat.format(ctx.getWipe().untilShopOpens()));
            case NOT_ENOUGH_COINS -> msg.send(player, "shop.refresh-no-coins",
                    "cost", Numbers.format(cost), "coin", currency.coin());
        }
        refresh();
    }
}

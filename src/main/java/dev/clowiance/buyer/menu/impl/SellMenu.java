package dev.clowiance.buyer.menu.impl;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.configuration.data.CurrencySettings;
import dev.clowiance.buyer.menu.Menu;
import dev.clowiance.buyer.menu.MenuItems;
import dev.clowiance.buyer.model.catalog.ItemCatalog;
import dev.clowiance.buyer.model.level.LevelDef;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.sale.SaleQuote;
import dev.clowiance.buyer.model.sale.SaleResult;
import dev.clowiance.buyer.util.ItemBuilder;
import dev.clowiance.buyer.util.Items;
import dev.clowiance.buyer.util.Numbers;
import dev.clowiance.buyer.util.TimeFormat;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// главное меню скупщика: верхние пять рядов свободны под предметы, нижний ряд занят кнопками
public final class SellMenu extends Menu {

    private static final int CONTENT_SLOTS = 45;
    private static final int SLOT_SHOP = 45;
    private static final int SLOT_AUTO = 46;
    private static final int SLOT_SETTINGS = 47;
    private static final int SLOT_LEVEL = 49;
    private static final int SLOT_COMMANDS = 51;
    private static final int SLOT_HELP = 52;
    private static final int SLOT_SELL = 53;

    private final BuyerProfile profile;

    public SellMenu(BuyerContext ctx, Player player, BuyerProfile profile) {
        super(ctx, player, 6);
        this.profile = profile;
    }

    @Override
    protected String title() {
        return ctx.getMessages().text("menu.sell.title");
    }

    @Override
    protected void render() {
        for (int slot = CONTENT_SLOTS; slot < size(); slot++) {
            set(slot, MenuItems.filler());
        }
        renderButtons();
    }

    private void renderButtons() {
        Messages msg = ctx.getMessages();
        boolean shopOpen = ctx.getWipe().shopOpen();

        set(SLOT_SHOP, ItemBuilder.of(Material.LODESTONE).name(msg.text("menu.sell.shop.name"))
                .lore(msg.list(shopOpen ? "menu.sell.shop.lore-open" : "menu.sell.shop.lore-closed",
                        "time", TimeFormat.format(ctx.getWipe().untilShopOpens()))).build(), event -> {
            if (ctx.getWipe().shopOpen()) {
                openNext(new ShopMenu(ctx, player, profile));
            } else {
                msg.send(player, "shop.closed", "time", TimeFormat.format(ctx.getWipe().untilShopOpens()));
            }
        });
        set(SLOT_AUTO, ItemBuilder.of(Material.NETHER_STAR).name(msg.text("menu.sell.auto.name"))
                .lore(msg.list("menu.sell.auto.lore")).build(),
                event -> openNext(new AutoSellMenu(ctx, player, profile)));
        set(SLOT_SETTINGS, ItemBuilder.of(Material.REPEATER).name(msg.text("menu.sell.settings.name"))
                .lore(msg.list("menu.sell.settings.lore")).build(),
                event -> openNext(new SettingsMenu(ctx, player, profile)));
        set(SLOT_LEVEL, levelIcon(), event -> openNext(new LevelsMenu(ctx, player, profile)));
        set(SLOT_COMMANDS, commandsIcon());
        set(SLOT_HELP, helpIcon());
        set(SLOT_SELL, sellIcon(), event -> sell());
    }

    private ItemStack levelIcon() {
        Messages msg = ctx.getMessages();
        var levels = ctx.getLevelManager();
        int max = levels.catalog().max();
        int current = levels.catalog().bonusPercent(profile.getLevel());
        ItemBuilder builder = ItemBuilder.of(Material.PLAYER_HEAD)
                .headTexture(levels.catalog().headTexture())
                .name(msg.text("menu.sell.level.name", "level", profile.getLevel(), "max", max));
        Optional<LevelDef> next = levels.next(profile);
        if (next.isEmpty()) {
            return builder.lore(msg.list("menu.sell.level.lore-max", "current", current)).build();
        }
        LevelDef def = next.get();
        builder.lore(msg.list("menu.sell.level.lore", "current", current, "next", def.bonusPercent()));
        builder.lore(LevelsMenu.requirements(ctx, player, profile, def));
        String footer;
        if (!levels.pointsEnough(profile, def)) {
            footer = "menu.sell.level.footer-no-points";
        } else if (!levels.coinsEnough(player, def)) {
            footer = "menu.sell.level.footer-no-coins";
        } else {
            footer = "menu.sell.level.footer-ready";
        }
        return builder.lore(msg.list(footer)).build();
    }

    private ItemStack commandsIcon() {
        Messages msg = ctx.getMessages();
        List<String> lore = new ArrayList<>(msg.list("menu.sell.commands.lore"));
        String wiki = ctx.getSettings().get().help().wiki();
        if (!wiki.isBlank()) {
            lore.addAll(msg.list("menu.sell.commands.wiki", "wiki", wiki));
        }
        return ItemBuilder.of(Material.WRITABLE_BOOK).name(msg.text("menu.sell.commands.name")).lore(lore).build();
    }

    private ItemStack helpIcon() {
        Messages msg = ctx.getMessages();
        CurrencySettings currency = ctx.getSettings().get().currency();
        long now = System.currentTimeMillis();
        List<String> lore = new ArrayList<>(msg.list("menu.sell.help.lore",
                "points", Numbers.format(profile.getPoints()),
                "earned", Numbers.format(profile.getPointsEarned()),
                "multiplier", String.format(Locale.ROOT, "%.2f", ctx.getCalculator().totalMultiplier(profile, now)),
                "coin", currency.coin(),
                "point", currency.point()));
        int booster = profile.activeBoosterPercent(now);
        if (booster > 0) {
            long left = Math.max(0, profile.getBoosterUntil() - now);
            lore.addAll(msg.list("menu.sell.help.booster", "percent", booster,
                    "time", TimeFormat.format(Duration.ofMillis(left))));
        }
        return ItemBuilder.of(Material.BOOK).name(msg.text("menu.sell.help.name")).lore(lore).build();
    }

    private ItemStack sellIcon() {
        Messages msg = ctx.getMessages();
        CurrencySettings currency = ctx.getSettings().get().currency();
        SaleQuote quote = previewQuote();
        if (quote.isEmpty()) {
            return ItemBuilder.of(Material.RED_STAINED_GLASS_PANE)
                    .name(msg.text("menu.sell.sell.empty-name"))
                    .lore(msg.list("menu.sell.sell.empty")).build();
        }
        return ItemBuilder.of(Material.LIME_STAINED_GLASS_PANE)
                .name(msg.text("menu.sell.sell.name", "items", quote.items()))
                .lore(msg.list("menu.sell.sell.lore",
                        "coins", Numbers.format(quote.coins()),
                        "points", Numbers.format(quote.points()),
                        "coin", currency.coin(),
                        "point", currency.point()))
                .build();
    }

    private SaleQuote previewQuote() {
        Map<Material, Integer> totals = new EnumMap<>(Material.class);
        for (int slot = 0; slot < CONTENT_SLOTS; slot++) {
            ItemStack stack = getInventory().getItem(slot);
            if (sellable(stack)) {
                totals.merge(stack.getType(), stack.getAmount(), Integer::sum);
            }
        }
        return totals.isEmpty() ? SaleQuote.EMPTY
                : ctx.getCalculator().quote(profile, totals, System.currentTimeMillis());
    }

    private boolean sellable(ItemStack stack) {
        ItemCatalog catalog = ctx.getCatalog().get();
        return stack != null && catalog.contains(stack.getType()) && Items.isPlain(stack);
    }

    private void sell() {
        Messages msg = ctx.getMessages();
        Map<Material, Integer> totals = new EnumMap<>(Material.class);
        Map<Integer, ItemStack> taken = new LinkedHashMap<>();
        for (int slot = 0; slot < CONTENT_SLOTS; slot++) {
            ItemStack stack = getInventory().getItem(slot);
            if (sellable(stack)) {
                totals.merge(stack.getType(), stack.getAmount(), Integer::sum);
                taken.put(slot, stack);
            }
        }
        if (taken.isEmpty()) {
            msg.send(player, "sale.nothing");
            return;
        }
        taken.keySet().forEach(slot -> getInventory().setItem(slot, null));

        Optional<SaleResult> result = ctx.getSales().sell(player, profile, totals);
        if (result.isEmpty()) {
            taken.forEach((slot, stack) -> getInventory().setItem(slot, stack));
            msg.send(player, "sale.failed");
            return;
        }
        SaleQuote quote = result.get().quote();
        ctx.getReporter().send(player, quote.items(), quote.coins(), quote.points());
        if (result.get().multiplierGrew()) {
            msg.send(player, "sale.multiplier-up",
                    "multiplier", String.format(Locale.ROOT, "%.2f", result.get().multiplierAfter()));
        }
        renderButtons();
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        boolean inTop = event.getClickedInventory() == getInventory();
        // двойной клик собирает предметы со всех слотов, включая кнопки
        if (event.getClick() == ClickType.DOUBLE_CLICK || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        if (inTop && event.getRawSlot() >= CONTENT_SLOTS) {
            event.setCancelled(true);
            runAction(event);
            return;
        }
        // подсказка цены для предмета, с которым игрок работает в меню
        ItemStack hint = event.getCurrentItem() != null && !event.getCurrentItem().getType().isAir()
                ? event.getCurrentItem() : event.getCursor();
        ctx.getTooltip().showInMenu(player, profile, hint);
        scheduleRefresh();
    }

    @Override
    public void onDrag(InventoryDragEvent event) {
        for (int slot : event.getRawSlots()) {
            if (slot >= CONTENT_SLOTS && slot < size()) {
                event.setCancelled(true);
                return;
            }
        }
        scheduleRefresh();
    }

    // кнопку продажи пересчитываем после того, как сервер применил перенос предметов
    private void scheduleRefresh() {
        ctx.getRunner().runEntity(player, () -> set(SLOT_SELL, sellIcon(), event -> sell()));
    }

    @Override
    public void onClose(InventoryCloseEvent event) {
        for (int slot = 0; slot < CONTENT_SLOTS; slot++) {
            ItemStack stack = getInventory().getItem(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            getInventory().setItem(slot, null);
            player.getInventory().addItem(stack).values()
                    .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        }
    }
}

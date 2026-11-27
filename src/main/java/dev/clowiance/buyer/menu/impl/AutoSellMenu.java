package dev.clowiance.buyer.menu.impl;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.configuration.data.CurrencySettings;
import dev.clowiance.buyer.menu.MenuItems;
import dev.clowiance.buyer.menu.PagedMenu;
import dev.clowiance.buyer.model.catalog.Category;
import dev.clowiance.buyer.model.catalog.SellableItem;
import dev.clowiance.buyer.model.profile.AutoSellMode;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.util.Cycle;
import dev.clowiance.buyer.util.ItemBuilder;
import dev.clowiance.buyer.util.Numbers;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// слева кнопки категорий, справа предметы открытой категории, внизу режим и массовые кнопки
public final class AutoSellMenu extends PagedMenu<SellableItem> {

    private static final int[] CATEGORY_SLOTS = {0, 9, 18, 27, 36};
    private static final List<Integer> CONTENT = buildContentSlots();
    private static final int SLOT_ENABLE_ALL = 46;
    private static final int SLOT_DISABLE_ALL = 47;
    private static final int SLOT_MODE = 49;
    private static final int SLOT_PREV = 51;
    private static final int SLOT_NEXT = 52;
    private static final int SLOT_BACK = 53;

    private final BuyerProfile profile;
    private Category selected;

    public AutoSellMenu(BuyerContext ctx, Player player, BuyerProfile profile) {
        super(ctx, player, 6);
        this.profile = profile;
        List<Category> categories = ctx.getCatalog().get().categories();
        this.selected = categories.isEmpty() ? null : categories.get(0);
    }

    @Override
    protected String title() {
        return ctx.getMessages().text("menu.auto.title");
    }

    @Override
    protected void render() {
        Messages msg = ctx.getMessages();
        // разделитель после категорий и тёмная полоса под предметами
        for (int slot : new int[]{1, 10, 19, 28}) {
            set(slot, MenuItems.filler());
        }
        for (int slot = 37; slot <= 45; slot++) {
            set(slot, MenuItems.filler());
        }
        set(SLOT_ENABLE_ALL, ItemBuilder.of(Material.LIME_DYE).name(msg.text("menu.auto.all.name"))
                .lore(msg.list("menu.auto.all.lore")).build(), event -> {
            profile.addToFilter(selectedMaterials());
            refresh();
        });
        set(SLOT_DISABLE_ALL, ItemBuilder.of(Material.RED_DYE).name(msg.text("menu.auto.clear.name"))
                .lore(msg.list("menu.auto.clear.lore")).build(), event -> {
            profile.removeFromFilter(selectedMaterials());
            refresh();
        });
        set(SLOT_MODE, modeIcon(), event -> {
            AutoSellMode mode = Cycle.step(profile.getAutoMode(), event);
            profile.setAutoMode(mode);
            msg.send(player, "autosell." + mode.name().toLowerCase(Locale.ROOT));
            refresh();
        });
        set(SLOT_BACK, backIcon(), event -> openNext(new SellMenu(ctx, player, profile)));

        List<Category> categories = ctx.getCatalog().get().categories();
        for (int i = 0; i < CATEGORY_SLOTS.length && i < categories.size(); i++) {
            Category category = categories.get(i);
            set(CATEGORY_SLOTS[i], categoryIcon(category), event -> {
                selected = category;
                page = 0;
                refresh();
            });
        }
        renderPage(SLOT_PREV, SLOT_NEXT);
    }

    private ItemStack categoryIcon(Category category) {
        Messages msg = ctx.getMessages();
        boolean open = category.equals(selected);
        return ItemBuilder.of(category.icon())
                .name(msg.text("menu.auto.category.name", "category", category.name()))
                .lore(msg.list(open ? "menu.auto.category.lore-open" : "menu.auto.category.lore",
                        "points", Numbers.format(profile.categoryPoints(category.id())),
                        "point", ctx.getSettings().get().currency().point()))
                .glow(open).build();
    }

    private List<Material> selectedMaterials() {
        return entries().stream().map(SellableItem::material).toList();
    }

    @Override
    protected List<SellableItem> entries() {
        return selected == null ? ctx.getCatalog().get().all() : ctx.getCatalog().get().inCategory(selected);
    }

    @Override
    protected List<Integer> contentSlots() {
        return CONTENT;
    }

    @Override
    protected ItemStack icon(SellableItem item) {
        Messages msg = ctx.getMessages();
        CurrencySettings currency = ctx.getSettings().get().currency();
        long now = System.currentTimeMillis();
        boolean enabled = profile.filtered(item.material());

        List<String> lore = new ArrayList<>(msg.list("menu.auto.item.lore",
                "coins", Numbers.format(Numbers.round1(ctx.getCalculator().unitPrice(profile, item, now))),
                "points", Numbers.format(ctx.getCalculator().unitPoints(profile, item, now)),
                "coin", currency.coin(), "point", currency.point()));
        // что влияет на цену: спрос, уровень и бустер
        int demand = ctx.getCalculator().demandPercent(profile, item.material(), now);
        lore.add(msg.text("menu.auto.item.demand", "color", demand < 0 ? "&c" : "&a", "percent", demand));
        int level = ctx.getLevelManager().catalog().bonusPercent(profile.getLevel());
        if (level > 0) {
            lore.add(msg.text("menu.auto.item.level", "percent", level));
        }
        int booster = profile.activeBoosterPercent(now);
        if (booster > 0) {
            lore.add(msg.text("menu.auto.item.booster", "percent", booster));
        }
        lore.add("");
        lore.add(msg.text(enabled ? "menu.auto.item.enabled" : "menu.auto.item.disabled"));
        lore.add("");
        lore.add(msg.text(enabled ? "menu.auto.item.click-off" : "menu.auto.item.click-on"));
        return ItemBuilder.of(item.material()).name(msg.text("menu.auto.item.name", "name", item.name()))
                .lore(lore).glow(enabled).build();
    }

    // переключение только левой кнопкой, как в подсказке предмета
    @Override
    protected void onEntryClick(SellableItem entry, InventoryClickEvent event) {
        if (event.isLeftClick()) {
            profile.toggleFilter(entry.material());
            refresh();
        }
    }

    private ItemStack modeIcon() {
        Messages msg = ctx.getMessages();
        List<String> lore = new ArrayList<>();
        lore.add("");
        for (AutoSellMode mode : AutoSellMode.values()) {
            String label = msg.raw("menu.auto.mode." + mode.name().toLowerCase(Locale.ROOT));
            lore.add(msg.text(mode == profile.getAutoMode() ? "menu.choice.selected" : "menu.choice.other",
                    "label", label));
        }
        lore.addAll(msg.list("menu.auto.mode.footer"));
        return ItemBuilder.of(Material.COMPARATOR).name(msg.text("menu.auto.mode.name")).lore(lore).build();
    }

    // четыре ряда по семь предметов правее разделителя
    private static List<Integer> buildContentSlots() {
        List<Integer> slots = new ArrayList<>();
        for (int row = 0; row < 4; row++) {
            for (int col = 2; col <= 8; col++) {
                slots.add(row * 9 + col);
            }
        }
        return List.copyOf(slots);
    }
}

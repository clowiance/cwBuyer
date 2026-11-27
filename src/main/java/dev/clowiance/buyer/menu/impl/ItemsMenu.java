package dev.clowiance.buyer.menu.impl;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.menu.MenuItems;
import dev.clowiance.buyer.menu.PagedMenu;
import dev.clowiance.buyer.model.catalog.Category;
import dev.clowiance.buyer.model.catalog.SellableItem;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.util.Cycle;
import dev.clowiance.buyer.util.ItemBuilder;
import dev.clowiance.buyer.util.Numbers;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// список всех товаров скупщика с сортировкой, фильтром по категории и статистикой
public final class ItemsMenu extends PagedMenu<SellableItem> {

    private enum Sort {
        HOT, EXPENSIVE, CHEAP, ALPHA
    }

    private static final List<Integer> CONTENT = contentSlots(4);
    private static final int SLOT_PREV = 45;
    private static final int SLOT_BACK = 46;
    private static final int SLOT_CATEGORY = 48;
    private static final int SLOT_SORT = 50;
    private static final int SLOT_NEXT = 53;

    private final BuyerProfile profile;
    private Sort sort = Sort.HOT;
    // null означает «все категории»
    private Category category;

    public ItemsMenu(BuyerContext ctx, Player player, BuyerProfile profile) {
        super(ctx, player, 6);
        this.profile = profile;
    }

    @Override
    protected String title() {
        return ctx.getMessages().text("menu.items.title");
    }

    @Override
    protected void render() {
        Messages msg = ctx.getMessages();
        for (int slot = 0; slot < size(); slot++) {
            set(slot, slot % 9 == 0 || slot % 9 == 8 ? MenuItems.side() : MenuItems.filler());
        }
        set(SLOT_BACK, backIcon(), event -> openNext(new SellMenu(ctx, player, profile)));
        set(SLOT_SORT, sortIcon(), event -> {
            sort = Cycle.step(sort, event);
            page = 0;
            refresh();
        });
        set(SLOT_CATEGORY, categoryIcon(), event -> {
            cycleCategory(!event.isRightClick());
            page = 0;
            refresh();
        });
        renderPage(SLOT_PREV, SLOT_NEXT);
    }

    @Override
    protected List<SellableItem> entries() {
        long now = System.currentTimeMillis();
        List<SellableItem> list = new ArrayList<>(category == null
                ? ctx.getCatalog().get().all() : ctx.getCatalog().get().inCategory(category));
        Comparator<SellableItem> comparator = switch (sort) {
            case HOT -> Comparator.comparingDouble(
                    (SellableItem item) -> ctx.getStats().soldCoinsWindow(item.material(), now)).reversed();
            case EXPENSIVE -> Comparator.comparingDouble(
                    (SellableItem item) -> ctx.getCalculator().unitPrice(profile, item, now)).reversed();
            case CHEAP -> Comparator.comparingDouble(
                    (SellableItem item) -> ctx.getCalculator().unitPrice(profile, item, now));
            case ALPHA -> Comparator.comparing(SellableItem::name);
        };
        list.sort(comparator);
        return list;
    }

    @Override
    protected List<Integer> contentSlots() {
        return CONTENT;
    }

    @Override
    protected ItemStack icon(SellableItem item) {
        Messages msg = ctx.getMessages();
        long now = System.currentTimeMillis();
        var currency = ctx.getSettings().get().currency();
        double price = ctx.getCalculator().unitPrice(profile, item, now);
        return ItemBuilder.of(item.material())
                .name(msg.text("menu.items.item.name", "name", item.name(), "category", item.category().name()))
                .lore(msg.list("menu.items.item.lore",
                        "price", Numbers.format(Math.round(price)),
                        "stars", MenuItems.stars(item.difficulty()),
                        "sold72", Numbers.compact(ctx.getStats().soldCoinsWindow(item.material(), now)),
                        "soldwipe", Numbers.compact(ctx.getStats().soldCoinsTotal(item.material())),
                        "coin", currency.coin()))
                .build();
    }

    @Override
    protected void onEntryClick(SellableItem entry, InventoryClickEvent event) {
        // справочное меню, клик по товару ничего не делает
    }

    private ItemStack sortIcon() {
        Messages msg = ctx.getMessages();
        List<String> lore = new ArrayList<>();
        lore.add("");
        for (Sort value : Sort.values()) {
            lore.add(msg.text(value == sort ? "menu.choice.selected" : "menu.choice.other",
                    "label", msg.raw("menu.items.sort." + value.name().toLowerCase())));
        }
        lore.addAll(msg.list("menu.items.footer"));
        return ItemBuilder.of(Material.HOPPER).name(msg.text("menu.items.sort.name")).lore(lore).build();
    }

    private ItemStack categoryIcon() {
        Messages msg = ctx.getMessages();
        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.add(msg.text(category == null ? "menu.choice.selected" : "menu.choice.other",
                "label", msg.raw("menu.items.category.all")));
        for (Category value : ctx.getCatalog().get().categories()) {
            lore.add(msg.text(value.equals(category) ? "menu.choice.selected" : "menu.choice.other",
                    "label", value.name()));
        }
        lore.addAll(msg.list("menu.items.footer"));
        return ItemBuilder.of(category == null ? Material.CHEST : category.icon())
                .name(msg.text("menu.items.category.name")).lore(lore).build();
    }

    // кольцо из «все категории» и самих категорий, лкм вперед, пкм назад
    private void cycleCategory(boolean forward) {
        List<Category> all = ctx.getCatalog().get().categories();
        if (all.isEmpty()) {
            return;
        }
        int ring = all.size() + 1;
        int index = category == null ? 0 : all.indexOf(category) + 1;
        index = (index + (forward ? 1 : ring - 1)) % ring;
        category = index == 0 ? null : all.get(index - 1);
    }

    static List<Integer> contentSlots(int rows) {
        List<Integer> slots = new ArrayList<>();
        for (int row = 1; row <= rows; row++) {
            for (int col = 1; col <= 7; col++) {
                slots.add(row * 9 + col);
            }
        }
        return List.copyOf(slots);
    }
}

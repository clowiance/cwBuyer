package dev.clowiance.buyer.menu;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.util.ItemBuilder;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public abstract class PagedMenu<T> extends Menu {

    protected int page;

    protected PagedMenu(BuyerContext ctx, Player player, int rows) {
        super(ctx, player, rows);
    }

    protected abstract List<T> entries();

    protected abstract List<Integer> contentSlots();

    protected abstract ItemStack icon(T entry);

    protected abstract void onEntryClick(T entry, InventoryClickEvent event);

    protected final int pages() {
        int perPage = contentSlots().size();
        return Math.max(1, (entries().size() + perPage - 1) / perPage);
    }

    protected final void renderPage(int prevSlot, int nextSlot) {
        List<T> all = entries();
        List<Integer> slots = contentSlots();
        int pages = pages();
        page = Math.max(0, Math.min(page, pages - 1));

        for (int i = 0; i < slots.size(); i++) {
            int index = page * slots.size() + i;
            if (index >= all.size()) {
                break;
            }
            T entry = all.get(index);
            set(slots.get(i), icon(entry), event -> onEntryClick(entry, event));
        }
        if (page > 0) {
            set(prevSlot, navigation("menu.nav.prev"), event -> {
                page--;
                refresh();
            });
        }
        if (page < pages - 1) {
            set(nextSlot, navigation("menu.nav.next"), event -> {
                page++;
                refresh();
            });
        }
    }

    private ItemStack navigation(String key) {
        return ItemBuilder.of(Material.ARROW)
                .name(ctx.getMessages().text(key + ".name"))
                .lore(ctx.getMessages().list(key + ".lore", "page", page + 1, "pages", pages()))
                .build();
    }
}

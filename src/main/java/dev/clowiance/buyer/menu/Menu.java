package dev.clowiance.buyer.menu;

import dev.clowiance.buyer.BuyerContext;

import dev.clowiance.buyer.util.ItemBuilder;

import lombok.Getter;
import org.bukkit.Material;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public abstract class Menu {

    protected final BuyerContext ctx;
    @Getter
    protected final Player player;
    private final int rows;
    @Getter
    private Inventory inventory;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();

    protected Menu(BuyerContext ctx, Player player, int rows) {
        this.ctx = ctx;
        this.player = player;
        this.rows = rows;
    }

    protected abstract String title();

    // расставляет предметы через set, вызывается при открытии и обновлении
    protected abstract void render();

    public final void open() {
        inventory = Bukkit.createInventory(null, rows * 9, title());
        actions.clear();
        render();
        // регистрация до открытия, иначе первое событие клика не найдет меню
        ctx.getMenus().register(inventory, this);
        player.openInventory(inventory);
    }

    public final void refresh() {
        if (inventory == null) {
            return;
        }
        inventory.clear();
        actions.clear();
        render();
    }

    protected final void set(int slot, ItemStack item, Consumer<InventoryClickEvent> action) {
        inventory.setItem(slot, item);
        if (action != null) {
            actions.put(slot, action);
        }
    }

    protected final void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    protected final ItemStack backIcon() {
        return ItemBuilder.of(Material.ARROW).name(ctx.getMessages().text("menu.back.name")).build();
    }

    protected final int size() {
        return rows * 9;
    }

    protected final void openNext(Menu next) {
        ctx.getMenus().open(next);
    }

    public void onClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getClickedInventory() != inventory) {
            return;
        }
        Consumer<InventoryClickEvent> action = actions.get(event.getRawSlot());
        if (action != null) {
            action.accept(event);
        }
    }

    public void onDrag(InventoryDragEvent event) {
        event.setCancelled(true);
    }

    public void onClose(InventoryCloseEvent event) {
    }

    // выполнить кнопку, если она назначена на слот
    protected final boolean runAction(InventoryClickEvent event) {
        Consumer<InventoryClickEvent> action = actions.get(event.getRawSlot());
        if (action == null) {
            return false;
        }
        action.accept(event);
        return true;
    }
}

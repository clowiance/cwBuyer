package dev.clowiance.buyer.menu;

import dev.clowiance.buyer.task.Runner;

import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

@RequiredArgsConstructor
public final class MenuManager implements Listener {

    private final Runner runner;
    private final Logger log;
    // инвентарь не переопределяет equals, поэтому ключ работает по ссылке
    private final Map<Inventory, Menu> open = new ConcurrentHashMap<>();

    void register(Inventory inventory, Menu menu) {
        open.put(inventory, menu);
    }

    // открытие всегда в потоке игрока, на следующем тике, чтобы не менять инвентарь внутри клика
    public void open(Menu menu) {
        Player player = menu.getPlayer();
        runner.runEntity(player, menu::open);
    }

    public void closeAll() {
        for (Menu menu : new ArrayList<>(open.values())) {
            try {
                menu.getPlayer().closeInventory();
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "Не удалось закрыть меню при остановке", e);
            }
        }
        open.clear();
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Menu menu = open.get(event.getView().getTopInventory());
        if (menu != null) {
            menu.onClick(event);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        Menu menu = open.get(event.getView().getTopInventory());
        if (menu != null) {
            menu.onDrag(event);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        Menu menu = open.remove(event.getInventory());
        if (menu != null) {
            menu.onClose(event);
        }
    }
}

package dev.clowiance.buyer.autosell;

import dev.clowiance.buyer.model.catalog.ItemCatalog;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.profile.IgnoreMode;
import dev.clowiance.buyer.model.profile.MessageMode;
import dev.clowiance.buyer.model.sale.SaleResult;
import dev.clowiance.buyer.sale.SaleManager;
import dev.clowiance.buyer.sale.SaleReporter;
import dev.clowiance.buyer.util.Items;
import dev.clowiance.buyer.util.Live;

import lombok.RequiredArgsConstructor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

@RequiredArgsConstructor
public final class AutoSellManager {

    private static final int STORAGE_SLOTS = 36;
    private static final int HOTBAR_SLOTS = 9;

    private final Live<ItemCatalog> catalog;
    private final SaleManager sales;
    private final SaleReporter reporter;

    // продаются только «чистые» предметы без названия, чар и прочих данных
    public boolean eligible(BuyerProfile profile, ItemStack stack) {
        // дешевые проверки раньше, чтобы не копировать метаданные зря
        return stack != null
                && catalog.get().contains(stack.getType())
                && profile.filtered(stack.getType())
                && Items.isPlain(stack);
    }

    // периодическая продажа накопленного из инвентаря, возвращает число проданных предметов
    public int sellInventory(Player player, BuyerProfile profile) {
        if (!profile.getAutoMode().active()) {
            return 0;
        }
        PlayerInventory inventory = player.getInventory();
        int held = inventory.getHeldItemSlot();
        IgnoreMode ignore = profile.getIgnoreMode();

        Map<Material, Integer> totals = new EnumMap<>(Material.class);
        Map<Integer, ItemStack> taken = new java.util.LinkedHashMap<>();
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
            if (ignore == IgnoreMode.HOTBAR && slot < HOTBAR_SLOTS) {
                continue;
            }
            if (ignore == IgnoreMode.HAND && slot == held) {
                continue;
            }
            ItemStack stack = inventory.getItem(slot);
            if (!eligible(profile, stack)) {
                continue;
            }
            totals.merge(stack.getType(), stack.getAmount(), Integer::sum);
            taken.put(slot, stack);
        }
        if (taken.isEmpty()) {
            return 0;
        }
        taken.keySet().forEach(slot -> inventory.setItem(slot, null));

        Optional<SaleResult> result = sales.sell(player, profile, totals);
        if (result.isEmpty()) {
            // продажа не прошла, возвращаем предметы на те же места
            taken.forEach(inventory::setItem);
            return 0;
        }
        if (profile.getMessageMode() != MessageMode.OFF) {
            reporter.add(player, result.get().quote());
        }
        return result.get().quote().items();
    }

    // быстрая продажа: предмет не попадает в инвентарь
    public boolean sellPickup(Player player, BuyerProfile profile, ItemStack stack) {
        if (!profile.getAutoMode().active() || !profile.isFastSell() || !eligible(profile, stack)) {
            return false;
        }
        Optional<SaleResult> result = sales.sell(player, profile, Map.of(stack.getType(), stack.getAmount()));
        if (result.isEmpty()) {
            return false;
        }
        if (profile.getMessageMode() != MessageMode.OFF) {
            reporter.add(player, result.get().quote());
        }
        return true;
    }
}

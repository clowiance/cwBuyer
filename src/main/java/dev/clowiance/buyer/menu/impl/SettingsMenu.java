package dev.clowiance.buyer.menu.impl;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.menu.Menu;
import dev.clowiance.buyer.menu.MenuItems;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.util.Cycle;
import dev.clowiance.buyer.util.ItemBuilder;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// лкм листает значения вниз, пкм вверх
public final class SettingsMenu extends Menu {

    private static final int SLOT_FAST = 11;
    private static final int SLOT_IGNORE = 13;
    private static final int SLOT_TOOLTIP = 15;
    private static final int SLOT_MESSAGE = 22;
    private static final int SLOT_BACK = 35;

    private final BuyerProfile profile;

    public SettingsMenu(BuyerContext ctx, Player player, BuyerProfile profile) {
        super(ctx, player, 4);
        this.profile = profile;
    }

    @Override
    protected String title() {
        return ctx.getMessages().text("menu.settings.title");
    }

    @Override
    protected void render() {
        // углы тёмные, по бокам оранжевые клетки, середина свободна
        for (int slot : new int[]{0, 8, 27}) {
            set(slot, MenuItems.filler());
        }
        for (int slot : new int[]{9, 17, 18, 26}) {
            set(slot, MenuItems.side());
        }
        set(SLOT_FAST, fastIcon(), event -> {
            profile.setFastSell(!profile.isFastSell());
            refresh();
        });
        set(SLOT_IGNORE, choiceIcon(Material.CHEST, "menu.settings.ignore", profile.getIgnoreMode()), event -> {
            profile.setIgnoreMode(Cycle.step(profile.getIgnoreMode(), event));
            refresh();
        });
        set(SLOT_TOOLTIP, choiceIcon(Material.PAPER, "menu.settings.tooltip", profile.getTooltipMode()), event -> {
            profile.setTooltipMode(Cycle.step(profile.getTooltipMode(), event));
            refresh();
        });
        set(SLOT_MESSAGE, choiceIcon(Material.BELL, "menu.settings.message", profile.getMessageMode()), event -> {
            profile.setMessageMode(Cycle.step(profile.getMessageMode(), event));
            refresh();
        });
        set(SLOT_BACK, backIcon(), event -> openNext(new SellMenu(ctx, player, profile)));
    }

    // название пластинки остается видимым, как в оригинальном меню
    private ItemStack fastIcon() {
        Messages msg = ctx.getMessages();
        String status = msg.raw(profile.isFastSell() ? "menu.settings.status.on" : "menu.settings.status.off");
        List<String> lore = new ArrayList<>(msg.list("menu.settings.fast.lore", "status", status));
        lore.addAll(msg.list("menu.settings.toggle-footer"));
        return ItemBuilder.of(Material.MUSIC_DISC_STRAD).hideExtras(false)
                .name(msg.text("menu.settings.fast.name")).lore(lore).build();
    }

    // список вариантов с отметкой выбранного, ключи вариантов совпадают с именами значений перечисления
    private <E extends Enum<E>> ItemStack choiceIcon(Material material, String base, E current) {
        Messages msg = ctx.getMessages();
        List<String> lore = new ArrayList<>();
        lore.add("");
        for (E value : current.getDeclaringClass().getEnumConstants()) {
            String label = msg.raw(base + "." + value.name().toLowerCase(Locale.ROOT));
            lore.add(msg.text(value == current ? "menu.choice.selected" : "menu.choice.other", "label", label));
        }
        if (msg.has(base + ".description")) {
            lore.addAll(msg.list(base + ".description"));
        }
        lore.addAll(msg.list("menu.settings.cycle-footer"));
        return ItemBuilder.of(material).name(msg.text(base + ".name")).lore(lore).build();
    }
}

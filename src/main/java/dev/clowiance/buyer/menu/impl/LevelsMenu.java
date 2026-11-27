package dev.clowiance.buyer.menu.impl;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.level.LevelManager;
import dev.clowiance.buyer.level.LevelManager.Result;
import dev.clowiance.buyer.level.LevelManager.State;
import dev.clowiance.buyer.menu.Menu;
import dev.clowiance.buyer.menu.MenuItems;
import dev.clowiance.buyer.model.level.LevelDef;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.util.ItemBuilder;
import dev.clowiance.buyer.util.Numbers;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class LevelsMenu extends Menu {

    // слоты уровней с первого по двадцатый
    static final int[] PATH = {
            36, 37, 28, 19, 10, 11, 12, 21, 30, 39,
            40, 41, 32, 23, 14, 15, 16, 25, 34, 43
    };
    private static final Set<Integer> RESERVED = Set.of(44, 53);
    private static final int SLOT_BACK = 53;

    private final BuyerProfile profile;

    public LevelsMenu(BuyerContext ctx, Player player, BuyerProfile profile) {
        super(ctx, player, 6);
        this.profile = profile;
    }

    @Override
    protected String title() {
        return ctx.getMessages().text("menu.levels.title");
    }

    @Override
    protected void render() {
        // верхний и нижний ряд тёмные, внутри оранжевые клетки вокруг дороги
        for (int slot = 0; slot < size(); slot++) {
            boolean border = slot < 9 || slot >= 45;
            set(slot, border ? MenuItems.filler() : MenuItems.side());
        }
        inventoryClear(36);
        inventoryClear(44);
        List<LevelDef> levels = ctx.getLevelManager().catalog().all();
        for (int i = 0; i < levels.size() && i < PATH.length; i++) {
            LevelDef def = levels.get(i);
            set(PATH[i], levelIcon(def), event -> buy(def));
        }
        set(SLOT_BACK, backIcon(), event -> openNext(new SellMenu(ctx, player, profile)));
    }

    // клетка без украшения, нужна для свободных мест в углу
    private void inventoryClear(int slot) {
        getInventory().setItem(slot, null);
    }

    private ItemStack levelIcon(LevelDef def) {
        Messages msg = ctx.getMessages();
        LevelManager levels = ctx.getLevelManager();
        State state = levels.state(player, profile, def);
        Material material = switch (state) {
            case OWNED -> Material.GREEN_DYE;
            case AVAILABLE -> Material.LIME_DYE;
            case NEXT -> Material.RED_DYE;
            case LOCKED -> Material.GRAY_DYE;
        };
        ItemBuilder builder = ItemBuilder.of(material)
                .name(msg.text(state == State.OWNED ? "menu.levels.level.name-owned" : "menu.levels.level.name",
                        "number", def.number()))
                .glow(state == State.OWNED || state == State.AVAILABLE);
        builder.lore(msg.list("menu.levels.level.lore",
                "bonus", def.bonusPercent(),
                "increment", levels.catalog().increment(def.number())));
        if (!def.opens().isBlank()) {
            builder.lore(msg.text("menu.levels.level.opens", "opens", def.opens()));
        }
        if (state != State.OWNED) {
            builder.lore("");
            builder.lore(requirements(ctx, player, profile, def));
        }
        String key = switch (state) {
            case OWNED -> "owned";
            case AVAILABLE -> "available";
            case LOCKED -> "locked";
            case NEXT -> !levels.pointsEnough(profile, def) ? "no-points" : "no-coins";
        };
        return builder.lore(msg.list("menu.levels.level.state." + key)).build();
    }

    // строки требований уровня: очки за вайп и, если нужны, монетки
    static List<String> requirements(BuyerContext ctx, Player player, BuyerProfile profile, LevelDef def) {
        Messages msg = ctx.getMessages();
        String coin = ctx.getSettings().get().currency().coin();
        String point = ctx.getSettings().get().currency().point();
        LevelManager levels = ctx.getLevelManager();
        List<String> lines = new ArrayList<>();
        lines.add(msg.text(levels.pointsEnough(profile, def)
                        ? "menu.requirement.points.ok" : "menu.requirement.points.no",
                "have", Numbers.shortFormat(profile.getPointsEarned()),
                "need", Numbers.shortFormat(def.earnedPoints()), "point", point));
        if (def.coins() > 0) {
            double balance = ctx.getEconomy().get().balance(player);
            lines.add(msg.text(levels.coinsEnough(player, def)
                            ? "menu.requirement.coins.ok" : "menu.requirement.coins.no",
                    "have", Numbers.shortFormat(balance),
                    "need", Numbers.shortFormat(def.coins()), "coin", coin));
        }
        return lines;
    }

    private void buy(LevelDef def) {
        Messages msg = ctx.getMessages();
        String coin = ctx.getSettings().get().currency().coin();
        Result result = ctx.getLevelManager().buy(player, profile, def.number());
        switch (result.status()) {
            case OK -> msg.send(player, "level.up", "level", def.number(), "bonus", def.bonusPercent());
            case NOT_NEXT -> msg.send(player, def.number() <= profile.getLevel() ? "level.owned" : "level.not-next");
            case NOT_ENOUGH_POINTS -> msg.send(player, "level.no-points");
            case NOT_ENOUGH_COINS -> msg.send(player, "level.no-coins", "coin", coin,
                    "coins", Numbers.format(def.coins()));
            case UNKNOWN -> msg.send(player, "level.not-next");
        }
        refresh();
    }
}

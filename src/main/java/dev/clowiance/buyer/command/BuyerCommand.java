package dev.clowiance.buyer.command;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.command.tab.Suggest;
import dev.clowiance.buyer.menu.Menu;
import dev.clowiance.buyer.menu.impl.AutoSellMenu;
import dev.clowiance.buyer.menu.impl.ItemsMenu;
import dev.clowiance.buyer.menu.impl.LevelsMenu;
import dev.clowiance.buyer.menu.impl.SellMenu;
import dev.clowiance.buyer.menu.impl.SettingsMenu;
import dev.clowiance.buyer.menu.impl.ShopMenu;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.util.TimeFormat;

import lombok.RequiredArgsConstructor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

@RequiredArgsConstructor
public final class BuyerCommand implements TabExecutor {

    private static final List<String> SUBCOMMANDS = List.of("shop", "items", "levels", "auto", "settings");

    private final BuyerContext ctx;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            ctx.getMessages().send(sender, "error.player-only");
            return true;
        }
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        if (profile == null) {
            ctx.getMessages().send(player, "error.loading");
            return true;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        Menu menu = switch (sub) {
            case "" -> new SellMenu(ctx, player, profile);
            case "items" -> new ItemsMenu(ctx, player, profile);
            case "levels" -> new LevelsMenu(ctx, player, profile);
            case "auto" -> new AutoSellMenu(ctx, player, profile);
            case "settings" -> new SettingsMenu(ctx, player, profile);
            case "shop" -> shopMenu(player, profile);
            default -> {
                ctx.getMessages().send(player, "error.unknown-sub");
                yield null;
            }
        };
        if (menu != null) {
            ctx.getMenus().open(menu);
        }
        return true;
    }

    // до открытия магазина после вайпа вместо меню приходит сообщение со временем ожидания
    private Menu shopMenu(Player player, BuyerProfile profile) {
        if (!ctx.getWipe().shopOpen()) {
            ctx.getMessages().send(player, "shop.closed", "time", TimeFormat.format(ctx.getWipe().untilShopOpens()));
            return null;
        }
        return new ShopMenu(ctx, player, profile);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        // подсказки только для игроков, консоль меню не открывает
        if (!(sender instanceof Player) || args.length != 1) {
            return List.of();
        }
        return Suggest.prefix(SUBCOMMANDS, args[0]);
    }
}

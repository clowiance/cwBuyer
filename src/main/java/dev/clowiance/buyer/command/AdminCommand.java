package dev.clowiance.buyer.command;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.command.tab.Suggest;
import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.util.Numbers;
import dev.clowiance.buyer.util.TimeFormat;

import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

@RequiredArgsConstructor
public final class AdminCommand implements TabExecutor {

    private static final List<String> ROOT = List.of("reload", "info", "wipe", "points", "coins", "booster", "multiplier");

    private final BuyerContext ctx;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages msg = ctx.getMessages();
        if (!sender.hasPermission("cwbuyer.admin")) {
            msg.send(sender, "error.no-permission");
            return true;
        }
        if (args.length == 0) {
            msg.send(sender, "admin.usage");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> reload(sender);
            case "info" -> info(sender);
            case "wipe" -> wipe(sender, args);
            case "points" -> points(sender, args);
            case "coins" -> coins(sender, args);
            case "booster" -> booster(sender, args);
            case "multiplier" -> multiplier(sender, args);
            default -> msg.send(sender, "admin.usage");
        }
        return true;
    }

    private void reload(CommandSender sender) {
        ctx.reload();
        ctx.getMessages().send(sender, "admin.reloaded");
    }

    private void info(CommandSender sender) {
        var wipe = ctx.getWipe();
        ctx.getMessages().send(sender, "admin.info",
                "economy", ctx.getEconomy().get().name(),
                "items", ctx.getCatalog().get().size(),
                "products", ctx.getProducts().get().size(),
                "levels", ctx.getLevels().get().max(),
                "start", wipe.start(),
                "shop", wipe.shopOpen() ? "открыт" : "через " + TimeFormat.format(wipe.untilShopOpens()),
                "level", ctx.getInvest().level());
    }

    // вайп требует подтверждения, чтобы не стереть данные случайно
    private void wipe(CommandSender sender, String[] args) {
        Messages msg = ctx.getMessages();
        if (args.length < 2 || !args[1].equalsIgnoreCase("confirm")) {
            msg.send(sender, "admin.wipe-confirm");
            return;
        }
        ctx.getRunner().runAsync(() -> {
            try {
                ctx.getWipe().wipe();
                msg.send(sender, "admin.wiped");
            } catch (SQLException e) {
                ctx.getLog().log(Level.SEVERE, "Ошибка вайпа", e);
                msg.send(sender, "admin.failed");
            }
        });
    }

    private void points(CommandSender sender, String[] args) {
        Messages msg = ctx.getMessages();
        if (args.length < 4) {
            msg.send(sender, "admin.usage");
            return;
        }
        BuyerProfile profile = target(sender, args[2]);
        Long amount = parseLong(sender, args[3]);
        if (profile == null || amount == null) {
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "give" -> profile.grantPoints(amount);
            case "take" -> profile.addPoints(-Math.min(amount, profile.getPoints()));
            case "set" -> profile.setPointsAsAdmin(amount);
            default -> {
                msg.send(sender, "admin.usage");
                return;
            }
        }
        msg.send(sender, "admin.points-done", "player", profile.getName(),
                "points", Numbers.format(profile.getPoints()), "earned", Numbers.format(profile.getPointsEarned()));
    }

    private void coins(CommandSender sender, String[] args) {
        Messages msg = ctx.getMessages();
        if (args.length < 4) {
            msg.send(sender, "admin.usage");
            return;
        }
        BuyerProfile profile = target(sender, args[2]);
        Long amount = parseLong(sender, args[3]);
        if (profile == null || amount == null) {
            return;
        }
        if (!ctx.getEconomy().get().name().equals("internal")) {
            msg.send(sender, "admin.coins-external");
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "give" -> profile.addBalance(amount);
            case "take" -> profile.addBalance(-Math.min(amount, profile.getBalance()));
            default -> {
                msg.send(sender, "admin.usage");
                return;
            }
        }
        msg.send(sender, "admin.coins-done", "player", profile.getName(),
                "coins", Numbers.format(Numbers.round1(profile.getBalance())));
    }

    private void booster(CommandSender sender, String[] args) {
        Messages msg = ctx.getMessages();
        if (args.length < 4) {
            msg.send(sender, "admin.usage");
            return;
        }
        BuyerProfile profile = target(sender, args[1]);
        Long percent = parseLong(sender, args[2]);
        Long minutes = parseLong(sender, args[3]);
        if (profile == null || percent == null || minutes == null) {
            return;
        }
        long until = System.currentTimeMillis() + minutes * 60_000L;
        profile.setBooster(percent.intValue(), until);
        msg.send(sender, "admin.booster-done", "player", profile.getName(), "percent", percent, "minutes", minutes);
    }

    private void multiplier(CommandSender sender, String[] args) {
        Messages msg = ctx.getMessages();
        if (args.length < 3) {
            msg.send(sender, "admin.usage");
            return;
        }
        BuyerProfile profile = target(sender, args[1]);
        if (profile == null) {
            return;
        }
        try {
            double value = Double.parseDouble(args[2].replace(',', '.'));
            if (value <= 0 || value > 1000) {
                msg.send(sender, "error.number");
                return;
            }
            profile.setMultiplier(value);
            msg.send(sender, "admin.multiplier-done", "player", profile.getName(), "multiplier", value);
        } catch (NumberFormatException e) {
            msg.send(sender, "error.number");
        }
    }

    private BuyerProfile target(CommandSender sender, String name) {
        Player player = Bukkit.getPlayerExact(name);
        BuyerProfile profile = player == null ? null : ctx.getProfiles().find(player.getUniqueId());
        if (profile == null) {
            ctx.getMessages().send(sender, "error.player-not-found", "player", name);
        }
        return profile;
    }

    private Long parseLong(CommandSender sender, String raw) {
        try {
            long value = Long.parseLong(raw);
            if (value < 0) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException e) {
            ctx.getMessages().send(sender, "error.number");
            return null;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("cwbuyer.admin") || args.length == 0) {
            return List.of();
        }
        String typed = args[args.length - 1];
        if (args.length == 1) {
            return Suggest.prefix(rootOptions(), typed);
        }
        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "wipe" -> args.length == 2 ? Suggest.prefix(List.of("confirm"), typed) : List.of();
            case "points" -> complete(sender, args, List.of("give", "take", "set"), true);
            case "coins" -> complete(sender, args, List.of("give", "take"), false);
            case "booster" -> boosterTab(sender, args);
            case "multiplier" -> multiplierTab(sender, args);
            default -> List.of();
        };
    }

    // coins показывается только когда включена внутренняя экономика, иначе команда все равно откажет
    private List<String> rootOptions() {
        boolean internal = ctx.getEconomy().get().name().equals("internal");
        return internal ? ROOT : ROOT.stream().filter(option -> !option.equals("coins")).toList();
    }

    // действие, игрок, число: для списания и установки предлагается текущий баланс игрока
    private List<String> complete(CommandSender sender, String[] args, List<String> actions, boolean points) {
        String typed = args[args.length - 1];
        return switch (args.length) {
            case 2 -> Suggest.prefix(actions, typed);
            case 3 -> Suggest.players(sender, typed);
            case 4 -> amounts(args, typed, points);
            default -> List.of();
        };
    }

    private List<String> amounts(String[] args, String typed, boolean points) {
        List<String> options = new ArrayList<>();
        String action = args[1].toLowerCase(Locale.ROOT);
        Player target = Bukkit.getPlayerExact(args[2]);
        BuyerProfile profile = target == null ? null : ctx.getProfiles().find(target.getUniqueId());
        // для give текущий баланс не нужен, для take и set он самое полезное значение
        if (profile != null && !action.equals("give")) {
            long current = points ? profile.getPoints() : Math.round(profile.getBalance());
            options.add(String.valueOf(current));
        }
        options.addAll(List.of("100", "1000", "10000", "100000", "1000000"));
        return Suggest.prefix(options, typed);
    }

    private List<String> boosterTab(CommandSender sender, String[] args) {
        String typed = args[args.length - 1];
        return switch (args.length) {
            case 2 -> Suggest.players(sender, typed);
            case 3 -> Suggest.numbers(typed, "10", "15", "20", "25", "50", "100");
            case 4 -> Suggest.numbers(typed, "15", "30", "60", "120", "720", "1440");
            default -> List.of();
        };
    }

    private List<String> multiplierTab(CommandSender sender, String[] args) {
        String typed = args[args.length - 1];
        return switch (args.length) {
            case 2 -> Suggest.players(sender, typed);
            case 3 -> multiplierValues(args[1], typed);
            default -> List.of();
        };
    }

    // текущий множитель игрока, база и потолок из конфига
    private List<String> multiplierValues(String playerName, String typed) {
        var sale = ctx.getSettings().get().sale();
        List<String> options = new ArrayList<>();
        Player target = Bukkit.getPlayerExact(playerName);
        BuyerProfile profile = target == null ? null : ctx.getProfiles().find(target.getUniqueId());
        if (profile != null) {
            options.add(format(profile.getMultiplier()));
        }
        options.add(format(sale.baseMultiplier()));
        options.add(format(sale.maxMultiplier()));
        return Suggest.prefix(options, typed);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}

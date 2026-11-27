package dev.clowiance.buyer.command;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.menu.impl.InvestMenu;

import lombok.RequiredArgsConstructor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.List;

@RequiredArgsConstructor
public final class InvestCommand implements TabExecutor {

    private final BuyerContext ctx;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            ctx.getMessages().send(sender, "error.player-only");
            return true;
        }
        if (ctx.getProfiles().find(player.getUniqueId()) == null) {
            ctx.getMessages().send(player, "error.loading");
            return true;
        }
        ctx.getMenus().open(new InvestMenu(ctx, player));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        // у команды нет аргументов, пустой список не дает клиенту подставлять имена игроков
        return List.of();
    }
}

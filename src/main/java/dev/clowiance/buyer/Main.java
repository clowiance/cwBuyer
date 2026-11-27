package dev.clowiance.buyer;

import dev.clowiance.buyer.command.AdminCommand;
import dev.clowiance.buyer.command.BuyerCommand;
import dev.clowiance.buyer.command.InvestCommand;
import dev.clowiance.buyer.listener.PickupListener;
import dev.clowiance.buyer.listener.ProfileListener;
import dev.clowiance.buyer.task.RunnerProvider;

import lombok.Getter;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

public class Main extends JavaPlugin {

    @Getter
    private BuyerContext context;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            context = new BuyerContext(this);
            context.start();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Не удалось запустить cwBuyer, проверьте настройки базы данных", e);
            if (context != null) {
                context.shutdown();
                context = null;
            }
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(context.getMenus(), this);
        getServer().getPluginManager().registerEvents(new ProfileListener(context), this);
        getServer().getPluginManager().registerEvents(new PickupListener(context), this);

        register("buyer", new BuyerCommand(context));
        register("invest", new InvestCommand(context));
        register("cwbuyer", new AdminCommand(context));

        getLogger().info("cwBuyer запущен, платформа: " + (RunnerProvider.isFolia() ? "Folia" : "Bukkit/Paper"));
    }

    @Override
    public void onDisable() {
        if (context != null) {
            context.shutdown();
        }
    }

    private void register(String name, TabExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Команда " + name + " не описана в plugin.yml");
            return;
        }
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }
}

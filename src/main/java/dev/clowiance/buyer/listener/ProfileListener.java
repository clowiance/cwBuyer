package dev.clowiance.buyer.listener;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.model.profile.BuyerProfile;

import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.sql.SQLException;
import java.util.logging.Level;

@RequiredArgsConstructor
public final class ProfileListener implements Listener {

    private final BuyerContext ctx;

    // профиль грузится до входа игрока, поэтому в игре он уже есть в памяти, круто да?
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        try {
            ctx.getProfiles().load(event.getUniqueId(), event.getName());
        } catch (SQLException e) {
            ctx.getLog().log(Level.SEVERE, "Не удалось загрузить профиль " + event.getName(), e);
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, ctx.getMessages().text("error.database"));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        if (profile != null) {
            ctx.getTicker().start(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        ctx.getTicker().stop(event.getPlayer().getUniqueId());
        ctx.getProfiles().unload(event.getPlayer().getUniqueId());
    }
}

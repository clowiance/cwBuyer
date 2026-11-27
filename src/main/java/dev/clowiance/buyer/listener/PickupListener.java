package dev.clowiance.buyer.listener;

import dev.clowiance.buyer.BuyerContext;
import dev.clowiance.buyer.model.profile.BuyerProfile;

import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;

// быстрая продажа: подобранный предмет сразу уходит скупщику
@RequiredArgsConstructor
public final class PickupListener implements Listener {

    private final BuyerContext ctx;

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        BuyerProfile profile = ctx.getProfiles().find(player.getUniqueId());
        if (profile == null) {
            return;
        }
        if (ctx.getAutoSell().sellPickup(player, profile, event.getItem().getItemStack())) {
            event.setCancelled(true);
            event.getItem().remove();
        }
    }
}

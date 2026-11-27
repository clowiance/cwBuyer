package dev.clowiance.buyer.sale;

import dev.clowiance.buyer.configuration.Messages;
import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.model.profile.MessageMode;
import dev.clowiance.buyer.model.sale.SaleQuote;
import dev.clowiance.buyer.profile.ProfileManager;
import dev.clowiance.buyer.util.Live;
import dev.clowiance.buyer.util.Numbers;

import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// копит результаты авто-продаж и отправляет одно сообщение вместо потока в чат
@RequiredArgsConstructor
public final class SaleReporter {

    private static final class Pending {
        int items;
        double coins;
        long points;
    }

    private final Messages messages;
    private final Live<Settings> settings;
    private final ProfileManager profiles;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public void add(Player player, SaleQuote quote) {
        Pending entry = pending.computeIfAbsent(player.getUniqueId(), id -> new Pending());
        synchronized (entry) {
            entry.items += quote.items();
            entry.coins += quote.coins();
            entry.points += quote.points();
        }
    }

    public void flush(Player player) {
        Pending entry = pending.remove(player.getUniqueId());
        if (entry == null) {
            return;
        }
        synchronized (entry) {
            send(player, entry.items, entry.coins, entry.points);
        }
        BuyerProfile profile = profiles.find(player.getUniqueId());
        if (profile != null && profile.getMessageMode() == MessageMode.SOUND) {
            // звук задается строкой, так он одинаков на всех версиях
            player.playSound(player.getLocation(), "entity.experience_orb.pickup", 0.6f, 1.4f);
        }
    }

    public void forget(UUID uuid) {
        pending.remove(uuid);
    }

    public void send(Player player, int items, double coins, long points) {
        var currency = settings.get().currency();
        messages.send(player, "sale.success",
                "items", items,
                "coins", Numbers.format(coins),
                "points", Numbers.format(points),
                "coin", currency.coin(),
                "point", currency.point());
    }
}

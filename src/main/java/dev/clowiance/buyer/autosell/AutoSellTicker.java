package dev.clowiance.buyer.autosell;

import dev.clowiance.buyer.configuration.Settings;
import dev.clowiance.buyer.configuration.data.AutoSellSettings;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.profile.ProfileManager;
import dev.clowiance.buyer.sale.SaleReporter;
import dev.clowiance.buyer.task.Runner;
import dev.clowiance.buyer.task.Task;
import dev.clowiance.buyer.util.Live;

import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// один таймер на игрока в потоке его региона: авто-продажа и подсказка цены
@RequiredArgsConstructor
public final class AutoSellTicker {

    private final Runner runner;
    private final Live<Settings> settings;
    private final ProfileManager profiles;
    private final AutoSellManager autoSell;
    private final PriceTooltip tooltip;
    private final SaleReporter reporter;

    private final Map<UUID, Task> tasks = new ConcurrentHashMap<>();

    public void start(Player player) {
        stop(player.getUniqueId());
        AutoSellSettings cfg = settings.get().autoSell();
        int period = cfg.tickInterval();
        int sellEvery = Math.max(1, cfg.sellIntervalTicks() / period);
        int tooltipEvery = Math.max(1, cfg.tooltipIntervalTicks() / period);
        int[] counter = {0};

        Task handle = runner.runEntityTimer(player, () -> {
            BuyerProfile profile = profiles.find(player.getUniqueId());
            if (profile == null) {
                return;
            }
            counter[0]++;
            if (counter[0] % sellEvery == 0) {
                autoSell.sellInventory(player, profile);
                reporter.flush(player);
            }
            if (counter[0] % tooltipEvery == 0) {
                tooltip.show(player, profile);
            }
        }, period, period);
        tasks.put(player.getUniqueId(), handle);
    }

    public void stop(UUID uuid) {
        Task handle = tasks.remove(uuid);
        if (handle != null) {
            handle.cancel();
        }
        reporter.forget(uuid);
    }

    public void stopAll() {
        tasks.values().forEach(Task::cancel);
        tasks.clear();
    }
}

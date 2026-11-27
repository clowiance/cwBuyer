package dev.clowiance.buyer.task.impl;

import dev.clowiance.buyer.task.Runner;
import dev.clowiance.buyer.task.Task;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.TimeUnit;

public final class FoliaRunner implements Runner {

    private final Plugin plugin;

    public FoliaRunner(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Task runGlobal(Runnable task) {
        ScheduledTask scheduled = Bukkit.getGlobalRegionScheduler().run(plugin, t -> task.run());
        return scheduled::cancel;
    }

    @Override
    public Task runGlobalTimer(Runnable task, long delayTicks, long periodTicks) {
        ScheduledTask scheduled = Bukkit.getGlobalRegionScheduler()
                .runAtFixedRate(plugin, t -> task.run(), Math.max(1, delayTicks), Math.max(1, periodTicks));
        return scheduled::cancel;
    }

    @Override
    public Task runAsync(Runnable task) {
        ScheduledTask scheduled = Bukkit.getAsyncScheduler().runNow(plugin, t -> task.run());
        return scheduled::cancel;
    }

    @Override
    public Task runAsyncTimer(Runnable task, long delayTicks, long periodTicks) {
        ScheduledTask scheduled = Bukkit.getAsyncScheduler().runAtFixedRate(plugin, t -> task.run(),
                Math.max(1, delayTicks) * 50, Math.max(1, periodTicks) * 50, TimeUnit.MILLISECONDS);
        return scheduled::cancel;
    }

    @Override
    public Task runEntity(Entity entity, Runnable task) {
        ScheduledTask scheduled = entity.getScheduler().run(plugin, t -> task.run(), null);
        return scheduled == null ? Task.NOOP : scheduled::cancel;
    }

    @Override
    public Task runEntityTimer(Entity entity, Runnable task, long delayTicks, long periodTicks) {
        ScheduledTask scheduled = entity.getScheduler().runAtFixedRate(plugin, t -> task.run(), null,
                Math.max(1, delayTicks), Math.max(1, periodTicks));
        return scheduled == null ? Task.NOOP : scheduled::cancel;
    }

    @Override
    public void cancelAll() {
        Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
        Bukkit.getAsyncScheduler().cancelTasks(plugin);
    }
}

package dev.clowiance.buyer.task.impl;

import dev.clowiance.buyer.task.Runner;
import dev.clowiance.buyer.task.Task;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

public final class BukkitRunner implements Runner {

    private final Plugin plugin;

    public BukkitRunner(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Task runGlobal(Runnable task) {
        BukkitTask bukkitTask = Bukkit.getScheduler().runTask(plugin, task);
        return bukkitTask::cancel;
    }

    @Override
    public Task runGlobalTimer(Runnable task, long delayTicks, long periodTicks) {
        BukkitTask bukkitTask = Bukkit.getScheduler().runTaskTimer(plugin, task, delayTicks, periodTicks);
        return bukkitTask::cancel;
    }

    @Override
    public Task runAsync(Runnable task) {
        BukkitTask bukkitTask = Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
        return bukkitTask::cancel;
    }

    @Override
    public Task runAsyncTimer(Runnable task, long delayTicks, long periodTicks) {
        BukkitTask bukkitTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, task, delayTicks, periodTicks);
        return bukkitTask::cancel;
    }

    @Override
    public Task runEntity(Entity entity, Runnable task) {
        return runGlobal(task);
    }

    @Override
    public Task runEntityTimer(Entity entity, Runnable task, long delayTicks, long periodTicks) {
        // сущность могла уйти, поэтому проверяем валидность на каждом тике
        BukkitTask[] holder = new BukkitTask[1];
        holder[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!entity.isValid()) {
                holder[0].cancel();
                return;
            }
            task.run();
        }, delayTicks, periodTicks);
        return () -> holder[0].cancel();
    }

    @Override
    public void cancelAll() {
        Bukkit.getScheduler().cancelTasks(plugin);
    }
}

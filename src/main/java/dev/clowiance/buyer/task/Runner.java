package dev.clowiance.buyer.task;

import org.bukkit.entity.Entity;

// единая точка планирования для bukkit/paper и folia
public interface Runner {

    Task runGlobal(Runnable task);

    Task runGlobalTimer(Runnable task, long delayTicks, long periodTicks);

    Task runAsync(Runnable task);

    Task runAsyncTimer(Runnable task, long delayTicks, long periodTicks);

    // выполнить в потоке региона сущности, на folia это единственный безопасный путь
    Task runEntity(Entity entity, Runnable task);

    Task runEntityTimer(Entity entity, Runnable task, long delayTicks, long periodTicks);

    void cancelAll();
}

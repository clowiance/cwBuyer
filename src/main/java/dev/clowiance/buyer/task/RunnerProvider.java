package dev.clowiance.buyer.task;

import dev.clowiance.buyer.task.impl.BukkitRunner;
import dev.clowiance.buyer.task.impl.FoliaRunner;

import lombok.experimental.UtilityClass;
import org.bukkit.plugin.Plugin;

@UtilityClass
public class RunnerProvider {

    public Runner create(Plugin plugin) {
        return isFolia() ? new FoliaRunner(plugin) : new BukkitRunner(plugin);
    }

    public boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}

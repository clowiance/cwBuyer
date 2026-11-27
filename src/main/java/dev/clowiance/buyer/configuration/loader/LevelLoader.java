package dev.clowiance.buyer.configuration.loader;

import dev.clowiance.buyer.model.level.LevelCatalog;
import dev.clowiance.buyer.model.level.LevelDef;

import lombok.experimental.UtilityClass;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

@UtilityClass
public class LevelLoader {

    public LevelCatalog load(FileConfiguration file, Logger log) {
        List<LevelDef> levels = new ArrayList<>();
        ConfigurationSection root = file.getConfigurationSection("levels");
        if (root == null) {
            log.warning("В levels.yml нет секции levels");
            return new LevelCatalog(levels, file.getString("head-texture", ""));
        }
        for (int number = 1; root.isConfigurationSection(String.valueOf(number)); number++) {
            ConfigurationSection level = root.getConfigurationSection(String.valueOf(number));
            levels.add(new LevelDef(number,
                    Math.max(0, level.getInt("bonus")),
                    Math.max(0, level.getLong("earned-points")),
                    Math.max(0, level.getLong("coins")),
                    level.getString("opens", "")));
        }
        if (levels.isEmpty()) {
            log.warning("В levels.yml не найдено ни одного уровня");
        }
        return new LevelCatalog(levels, file.getString("head-texture", ""));
    }
}

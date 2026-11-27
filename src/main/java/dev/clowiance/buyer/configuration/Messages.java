package dev.clowiance.buyer.configuration;

import dev.clowiance.buyer.util.Text;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

public final class Messages {

    private final Plugin plugin;
    private final Logger log;
    private final Set<String> reported = new HashSet<>();
    private volatile FileConfiguration file;
    private volatile FileConfiguration defaults;

    public Messages(Plugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        reload();
    }

    public void reload() {
        File target = new File(plugin.getDataFolder(), "messages.yml");
        if (!target.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        this.file = YamlConfiguration.loadConfiguration(target);
        InputStream stream = plugin.getResource("messages.yml");
        this.defaults = stream == null ? new YamlConfiguration()
                : YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        reported.clear();
    }

    // есть ли ключ в файле или в стандартных текстах
    public boolean has(String key) {
        return file.contains(key) || defaults.contains(key);
    }

    public String raw(String key) {
        String value = file.getString(key);
        if (value == null) {
            value = defaults.getString(key);
        }
        if (value == null) {
            reportMissing(key);
            return "<" + key + ">";
        }
        return value;
    }

    public String text(String key, Object... pairs) {
        return Text.color(Text.replace(raw(key), pairs));
    }

    public List<String> list(String key, Object... pairs) {
        List<String> lines = file.isList(key) ? file.getStringList(key) : defaults.getStringList(key);
        if (lines.isEmpty()) {
            reportMissing(key);
        }
        List<String> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            result.add(Text.replace(line, pairs));
        }
        return result;
    }

    public void send(CommandSender target, String key, Object... pairs) {
        target.sendMessage(Text.color(raw("prefix")) + text(key, pairs));
    }

    private void reportMissing(String key) {
        if (reported.add(key)) {
            log.warning("В messages.yml нет ключа " + key);
        }
    }
}

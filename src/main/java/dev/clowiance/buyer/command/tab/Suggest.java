package dev.clowiance.buyer.command.tab;

import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

// общие правила подсказок: регистр не важен, дубли убираются, скрытые игроки не показываются
@UtilityClass
public class Suggest {

    public List<String> prefix(Collection<String> options, String typed) {
        String needle = typed.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String option : new LinkedHashSet<>(options)) {
            if (option.toLowerCase(Locale.ROOT).startsWith(needle)) {
                result.add(option);
            }
        }
        return result;
    }

    public List<String> players(CommandSender sender, String typed) {
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (sender instanceof Player viewer && !viewer.canSee(player)) {
                continue;
            }
            names.add(player.getName());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return prefix(names, typed);
    }

    // числа подставляются только если игрок начал вводить число или ничего не ввел
    public List<String> numbers(String typed, String... options) {
        return prefix(List.of(options), typed);
    }
}

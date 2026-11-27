package dev.clowiance.buyer.util;

import lombok.experimental.UtilityClass;
import org.bukkit.ChatColor;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@UtilityClass
public class Text {

    private final Pattern HEX = Pattern.compile("&#([0-9a-fA-F]{6})");

    public String color(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        // сначала градиенты и теги, потом обычные hex и цветовые коды
        Matcher matcher = HEX.matcher(Gradients.apply(input));
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            StringBuilder hex = new StringBuilder("§x");
            for (char c : matcher.group(1).toCharArray()) {
                hex.append('§').append(c);
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(hex.toString()));
        }
        matcher.appendTail(out);
        return ChatColor.translateAlternateColorCodes('&', out.toString());
    }

    public List<String> color(List<String> lines) {
        List<String> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            result.add(color(line));
        }
        return result;
    }

    // подстановка {ключ} пар ключ-значение
    public String replace(String text, Object... pairs) {
        String result = text;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            result = result.replace('{' + String.valueOf(pairs[i]) + '}', String.valueOf(pairs[i + 1]));
        }
        return result;
    }

    public String strip(String input) {
        return input == null ? "" : ChatColor.stripColor(input);
    }

    // пример: melon_slice превращается в Melon Slice
    public String prettify(String enumName) {
        StringBuilder out = new StringBuilder();
        for (String part : enumName.toLowerCase().split("_")) {
            if (part.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return out.toString();
    }
}

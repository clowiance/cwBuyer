package dev.clowiance.buyer.util;

import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// градиенты в стиле minimessage: <gradient:#ff0000:#0000ff>текст</gradient> и <rainbow>текст</rainbow>
// внутри можно использовать форматирование &l &o &n &m &k, цветовые коды внутри градиента игнорируются
@UtilityClass
public class Gradients {

    private final Pattern GRADIENT = Pattern.compile("<gradient:([^>]+)>(.*?)</gradient>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private final Pattern RAINBOW = Pattern.compile("<rainbow(?::(\\d+))?>(.*?)</rainbow>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private final Pattern HEX_TAG = Pattern.compile("<#([0-9a-fA-F]{6})>");

    private final Map<String, Integer> NAMED = Map.ofEntries(
            Map.entry("black", 0x000000), Map.entry("dark_blue", 0x0000AA), Map.entry("dark_green", 0x00AA00),
            Map.entry("dark_aqua", 0x00AAAA), Map.entry("dark_red", 0xAA0000), Map.entry("dark_purple", 0xAA00AA),
            Map.entry("gold", 0xFFAA00), Map.entry("gray", 0xAAAAAA), Map.entry("dark_gray", 0x555555),
            Map.entry("blue", 0x5555FF), Map.entry("green", 0x55FF55), Map.entry("aqua", 0x55FFFF),
            Map.entry("red", 0xFF5555), Map.entry("light_purple", 0xFF55FF), Map.entry("yellow", 0xFFFF55),
            Map.entry("white", 0xFFFFFF));

    private final String FORMAT_CODES = "klmno";

    // раскрывает все теги в готовые цветовые последовательности, остальной текст не трогает
    public String apply(String input) {
        if (input.indexOf('<') < 0) {
            return input;
        }
        String result = HEX_TAG.matcher(input).replaceAll("&#$1");
        result = replace(result, GRADIENT, matcher -> gradient(matcher.group(2), parseColors(matcher.group(1))));
        result = replace(result, RAINBOW, matcher -> rainbow(matcher.group(2), matcher.group(1)));
        return result;
    }

    private String replace(String text, Pattern pattern, java.util.function.Function<Matcher, String> function) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(out, Matcher.quoteReplacement(function.apply(matcher)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private String gradient(String text, List<Integer> colors) {
        if (colors.isEmpty()) {
            return text;
        }
        return paint(text, position -> sample(colors, position));
    }

    // оттенок идет по кругу, необязательное число задает смещение начала в градусах
    private String rainbow(String text, String shift) {
        float offset = shift == null ? 0f : Float.parseFloat(shift) / 360f;
        return paint(text, position -> hsv((offset + position) % 1.0));
    }

    private record Glyph(char symbol, String formats) {
    }

    // каждому видимому символу свой цвет, пробелы цвета не получают и места в градиенте не занимают
    private String paint(String text, ColorAt colorAt) {
        List<Glyph> glyphs = glyphs(text);
        int visible = (int) glyphs.stream().filter(glyph -> !Character.isWhitespace(glyph.symbol())).count();
        StringBuilder out = new StringBuilder();
        int index = 0;
        for (Glyph glyph : glyphs) {
            if (Character.isWhitespace(glyph.symbol())) {
                out.append(glyph.symbol());
                continue;
            }
            double position = visible <= 1 ? 0 : (double) index / (visible - 1);
            out.append(hex(colorAt.at(position))).append(glyph.formats()).append(glyph.symbol());
            index++;
        }
        return out.toString();
    }

    @FunctionalInterface
    private interface ColorAt {
        int at(double position);
    }

    // разбор текста на символы с действующим форматированием, коды & внутри градиента потребляются
    private List<Glyph> glyphs(String text) {
        List<Glyph> glyphs = new ArrayList<>();
        StringBuilder formats = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '&' && i + 1 < text.length()) {
                char next = Character.toLowerCase(text.charAt(i + 1));
                if (next == '#' && isHex(text, i + 2)) {
                    i += 7;
                    continue;
                }
                if (FORMAT_CODES.indexOf(next) >= 0) {
                    String code = "§" + next;
                    if (formats.indexOf(code) < 0) {
                        formats.append(code);
                    }
                    i++;
                    continue;
                }
                if (next == 'r') {
                    formats.setLength(0);
                    i++;
                    continue;
                }
                if (Character.digit(next, 16) >= 0) {
                    i++;
                    continue;
                }
            }
            glyphs.add(new Glyph(c, formats.toString()));
        }
        return glyphs;
    }

    private boolean isHex(String text, int from) {
        if (from + 6 > text.length()) {
            return false;
        }
        for (int i = from; i < from + 6; i++) {
            if (Character.digit(text.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }

    private List<Integer> parseColors(String raw) {
        List<Integer> colors = new ArrayList<>();
        for (String part : raw.split(":")) {
            String value = part.trim().toLowerCase(Locale.ROOT);
            if (value.startsWith("#")) {
                value = value.substring(1);
            }
            if (value.length() == 6 && isHex(value, 0)) {
                colors.add(Integer.parseInt(value, 16));
            } else if (NAMED.containsKey(value)) {
                colors.add(NAMED.get(value));
            }
        }
        return colors;
    }

    // перевод оттенка в rgb без java.awt, на урезанных рантаймах его может не быть
    private int hsv(double hue) {
        double h = hue * 6.0;
        int sector = (int) Math.floor(h) % 6;
        double f = h - Math.floor(h);
        double saturation = 0.9;
        double p = 1.0 - saturation;
        double q = 1.0 - saturation * f;
        double t = 1.0 - saturation * (1.0 - f);
        double[] rgb = switch (sector) {
            case 0 -> new double[]{1.0, t, p};
            case 1 -> new double[]{q, 1.0, p};
            case 2 -> new double[]{p, 1.0, t};
            case 3 -> new double[]{p, q, 1.0};
            case 4 -> new double[]{t, p, 1.0};
            default -> new double[]{1.0, p, q};
        };
        return ((int) Math.round(rgb[0] * 255) << 16) | ((int) Math.round(rgb[1] * 255) << 8)
                | (int) Math.round(rgb[2] * 255);
    }

    // линейная интерполяция по равным отрезкам между соседними цветами
    private int sample(List<Integer> colors, double position) {
        if (colors.size() == 1) {
            return colors.get(0);
        }
        double scaled = position * (colors.size() - 1);
        int from = Math.min((int) Math.floor(scaled), colors.size() - 2);
        double local = scaled - from;
        int a = colors.get(from);
        int b = colors.get(from + 1);
        return (mix(a >> 16 & 0xFF, b >> 16 & 0xFF, local) << 16)
                | (mix(a >> 8 & 0xFF, b >> 8 & 0xFF, local) << 8)
                | mix(a & 0xFF, b & 0xFF, local);
    }

    private int mix(int from, int to, double ratio) {
        return (int) Math.round(from + (to - from) * ratio);
    }

    // §x§r§r§g§g§b§b
    private String hex(int rgb) {
        String digits = String.format("%06x", rgb & 0xFFFFFF);
        StringBuilder out = new StringBuilder("§x");
        for (char c : digits.toCharArray()) {
            out.append('§').append(c);
        }
        return out.toString();
    }
}
